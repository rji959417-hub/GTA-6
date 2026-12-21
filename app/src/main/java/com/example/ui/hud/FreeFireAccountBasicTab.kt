package com.example.ui.hud

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
internal fun FreeFireAccountBasicTab(
  data: FreeFireSettingsData,
  displayName: String,
  loginHistoryEntries: List<String>,
  onUpdate: (FreeFireSettingsData) -> Unit,
  onUploadSettingsSync: () -> String,
  onDownloadSettingsSync: () -> Pair<FreeFireSettingsData?, String>,
  onClearBrowserCache: () -> String,
  onReportNetworkIssues: () -> String,
  onDeleteAccount: () -> Unit,
) {
  val scrollState = rememberScrollState()
  var activeHelpId by remember { mutableStateOf<String?>(null) }
  var dialogKind by remember { mutableStateOf(AccountBasicDialogKind.NONE) }
  var pendingAgeRange by remember { mutableStateOf(data.ageRange) }
  var feedbackToast by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(feedbackToast) {
    if (feedbackToast != null) {
      delay(2400L)
      feedbackToast = null
    }
  }

  Column(modifier = Modifier.fillMaxSize().testTag("account_basic_tab_root")) {
    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
          Modifier.fillMaxSize()
            .verticalScroll(scrollState)
            .padding(top = 4.dp, bottom = 14.dp),
      ) {
        // 1. Account header + Security Level + Account FAQs
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth().padding(top = 1.dp, bottom = 2.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
          ) {
            Box(modifier = Modifier.width(12.dp).height(2.dp).background(CyberCyan))
            Text(
              text = "ACCOUNT",
              fontFamily = CyberTitleFont,
              fontWeight = FontWeight.Bold,
              fontSize = 11.sp,
              letterSpacing = 1.1.sp,
              color = CyberCyan,
            )
            Text(
              text = "SECURITY",
              fontFamily = CyberBodyFont,
              fontWeight = FontWeight.SemiBold,
              fontSize = 10.sp,
              color = CyberTextMuted,
            )
            val bars = data.securityLevelBars()
            Row(horizontalArrangement = Arrangement.spacedBy(2.5.dp)) {
              for (idx in 0 until 3) {
                Box(
                  modifier =
                    Modifier.width(6.dp)
                      .height(10.dp)
                      .clip(RoundedCornerShape(1.5.dp))
                      .background(if (idx < bars) CyberCyan else Color(0xFF1F3352))
                )
              }
            }
            AccountHelpSquareBadge(
              onClick = { activeHelpId = if (activeHelpId == "sec_level") null else "sec_level" },
              testTagName = "acc_sec_level_help",
            )
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier =
              Modifier.clickable { dialogKind = AccountBasicDialogKind.ACCOUNT_FAQS }
                .padding(horizontal = 4.dp, vertical = 2.dp)
                .testTag("acc_faqs_link"),
          ) {
            Icon(
              imageVector = Icons.Filled.Public,
              contentDescription = "Account FAQs",
              tint = CyberCyan,
              modifier = Modifier.size(13.dp),
            )
            Text(
              text = "Account FAQs >>",
              fontFamily = CyberBodyFont,
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold,
              color = CyberCyan,
              textDecoration = TextDecoration.Underline,
            )
          }
        }

        AccountHelpBanner(
          visible = activeHelpId == "sec_level",
          text =
            "Security Level (${data.securityLevelBars()}/3): Google Sign-In is active (2 bars). Link a Recovery email or Connect with Play Games to reach 3/3.",
        )

        // Status: Google Sign-In emblem + Name + Login History
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .cyberGlassPanel(cutPx = 10f)
              .padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
          Text(
            text = "Status:",
            fontFamily = CyberBodyFont,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = CyberTextMuted,
          )
          Spacer(modifier = Modifier.width(8.dp))
          GoogleGEmblem(modifier = Modifier.size(17.dp))
          Spacer(modifier = Modifier.width(7.dp))
          Text(
            text = displayName,
            fontFamily = CyberBodyFont,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = CyberText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          CyberActionButton(
            label = "Login History",
            onClick = { dialogKind = AccountBasicDialogKind.LOGIN_HISTORY },
            accentColor = CyberCyan,
            testTagName = "acc_login_history_btn",
            modifier = Modifier.height(26.dp),
          )
        }

        // Recovery email + Link
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .cyberGlassPanel(cutPx = 10f)
              .padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
          Text(
            text = "Recovery email:",
            fontFamily = CyberBodyFont,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = CyberTextMuted,
          )
          Spacer(modifier = Modifier.width(6.dp))
          val isBound = data.recoveryEmail.isNotBlank()
          Text(
            text = if (isBound) data.recoveryEmail else "Not bound",
            fontFamily = CyberBodyFont,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (isBound) CyberText else CyberMagenta,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Box(contentAlignment = Alignment.TopEnd) {
            CyberActionButton(
              label = if (isBound) "Bound" else "Link",
              onClick = { dialogKind = AccountBasicDialogKind.BIND_EMAIL },
              accentColor = CyberCyan,
              testTagName = "acc_bind_email_btn",
              modifier = Modifier.height(26.dp),
            )
            if (!isBound) {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.offset(x = 3.dp, y = (-4).dp)
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(CyberMagenta),
              ) {
                Icon(
                  imageVector = Icons.Filled.ThumbUp,
                  contentDescription = "Recommended",
                  tint = Color.White,
                  modifier = Modifier.size(8.dp),
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // 2. Age & Safety
        CyberSectionHeader("Age & Safety")

        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .cyberGlassPanel(cutPx = 10f)
              .padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
              text = "Age group",
              fontFamily = CyberBodyFont,
              fontSize = 12.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = CyberText,
            )
            Text(
              text = "You may change your setting once every 30 days.",
              fontFamily = CyberBodyFont,
              fontSize = 9.5.sp,
              color = CyberTextMuted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          CyberPillChipsRow(
            options = listOf("Below 18" to "Below 18", "18 or above" to "18 or above"),
            selectedValue = data.ageRange,
            onSelect = { nextAge ->
              val thirtyDaysMs = 30L * 24L * 60L * 60L * 1000L
              val elapsed = System.currentTimeMillis() - data.ageRangeLastChangedMs
              if (data.ageRange != nextAge) {
                if (data.ageRangeLastChangedMs > 0L && elapsed < thirtyDaysMs) {
                  val daysLeft = ((thirtyDaysMs - elapsed) / (24L * 60L * 60L * 1000L)).coerceAtLeast(1L)
                  feedbackToast = "Age setting locked for $daysLeft more day(s)"
                } else {
                  pendingAgeRange = nextAge
                  dialogKind = AccountBasicDialogKind.AGE_CONFIRM
                }
              }
            },
            testTagPrefix = "acc_age",
          )
        }

        Spacer(modifier = Modifier.height(2.dp))

        // 3. Language (keep language names unchanged)
        CyberSectionHeader("Language")
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier =
            Modifier.fillMaxWidth(0.45f)
              .cyberGlassPanel(cutPx = 10f)
              .clickable { dialogKind = AccountBasicDialogKind.LANGUAGE_PICKER }
              .padding(horizontal = 12.dp, vertical = 8.dp)
              .testTag("acc_language_picker"),
        ) {
          Text(
            text = data.appLanguage,
            fontFamily = CyberBodyFont,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = CyberText,
          )
          Icon(
            imageVector = Icons.Filled.SwapHoriz,
            contentDescription = "Change Language",
            tint = CyberCyan,
            modifier = Modifier.size(16.dp),
          )
        }

        Spacer(modifier = Modifier.height(2.dp))

        // 4. Tools
        CyberSectionHeader("Tools")

        // Cloud Settings (Settings Sync) [Save] [Restore]
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .cyberGlassPanel(cutPx = 10f)
                .padding(horizontal = 12.dp, vertical = 7.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.weight(1f),
            ) {
              Text(
                text = "Cloud Settings",
                fontFamily = CyberBodyFont,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = CyberText,
              )
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(15.dp).clip(CircleShape).border(1.1.dp, CyberCyan, CircleShape),
              ) {
                Icon(
                  imageVector = Icons.Filled.Check,
                  contentDescription = "Sync Ready",
                  tint = CyberCyan,
                  modifier = Modifier.size(10.dp),
                )
              }
            }
            AccountHelpSquareBadge(
              onClick = { activeHelpId = if (activeHelpId == "settings_sync") null else "settings_sync" },
              testTagName = "acc_settings_sync_help",
            )
            Spacer(modifier = Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              CyberActionButton(
                label = "Save",
                onClick = { feedbackToast = onUploadSettingsSync() },
                accentColor = CyberCyan,
                filled = true,
                testTagName = "acc_sync_upload_btn",
                modifier = Modifier.height(26.dp),
              )
              CyberActionButton(
                label = "Restore",
                onClick = {
                  val (restored, msg) = onDownloadSettingsSync()
                  if (restored != null) onUpdate(restored)
                  feedbackToast = msg
                },
                accentColor = CyberCyan,
                testTagName = "acc_sync_download_btn",
                modifier = Modifier.height(26.dp),
              )
            }
          }
          AccountHelpBanner(
            visible = activeHelpId == "settings_sync",
            text =
              "Save backs up your current Layout, Aim Speed, Visuals, Audio, and Privacy preferences. Restore brings back the last saved backup.",
          )
        }

        // Auto-save settings
        AccountSwitchRow(
          title = "Auto-save settings",
          checked = data.autoUploadSetting,
          testTagPrefix = "acc_auto_upload",
          onCheckedChange = { enabled ->
            onUpdate(data.copy(autoUploadSetting = enabled))
            if (enabled) feedbackToast = onUploadSettingsSync()
          },
        )

        // Browser Cache
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .cyberGlassPanel(cutPx = 10f)
              .padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
          Text(
            text = "Browser Cache",
            fontFamily = CyberBodyFont,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = CyberText,
            modifier = Modifier.weight(1f),
          )
          CyberActionButton(
            label = "Clear",
            onClick = { feedbackToast = onClearBrowserCache() },
            accentColor = CyberCyan,
            testTagName = "acc_clear_cache_btn",
            modifier = Modifier.height(26.dp),
          )
        }

        // Report connection problem
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .cyberGlassPanel(cutPx = 10f)
                .padding(horizontal = 12.dp, vertical = 7.dp),
          ) {
            Text(
              text = "Report connection problem",
              fontFamily = CyberBodyFont,
              fontSize = 12.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = CyberText,
              modifier = Modifier.weight(1f),
            )
            AccountHelpSquareBadge(
              onClick = { activeHelpId = if (activeHelpId == "report_net") null else "report_net" },
              testTagName = "acc_report_net_help",
            )
            Spacer(modifier = Modifier.width(8.dp))
            CyberActionButton(
              label = "Report",
              onClick = { feedbackToast = onReportNetworkIssues() },
              accentColor = CyberCyan,
              testTagName = "acc_report_net_btn",
              modifier = Modifier.height(26.dp),
            )
          }
          AccountHelpBanner(
            visible = activeHelpId == "report_net",
            text =
              "Runs an instant network & voice transport diagnostic on your current connection and logs latency/ping telemetry.",
          )
        }

        Spacer(modifier = Modifier.height(2.dp))

        // 5. Privacy (Visibility)
        CyberSectionHeader("Privacy")

        AccountSwitchRow(
          title = "Let friends spectate",
          checked = data.allowFriendsToSpectate,
          showHelpIcon = true,
          showHelpBanner = activeHelpId == "spectate",
          helpText = "When On, friends in your Lobby list can spectate your live ranked matches.",
          onToggleHelp = { activeHelpId = if (activeHelpId == "spectate") null else "spectate" },
          testTagPrefix = "acc_spectate",
          onCheckedChange = { onUpdate(data.copy(allowFriendsToSpectate = it)) },
        )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .cyberGlassPanel(cutPx = 10f)
              .padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
          Text(
            text = "Profile visibility",
            fontFamily = CyberBodyFont,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = CyberText,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
          )
          CyberPillChipsRow(
            options = listOf("Private" to "Private", "Public" to "Public"),
            selectedValue = if (data.allowOthersToViewRole) "Public" else "Private",
            onSelect = { onUpdate(data.copy(allowOthersToViewRole = it == "Public")) },
            testTagPrefix = "acc_view_role",
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .cyberGlassPanel(cutPx = 10f)
              .padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
          Text(
            text = "Let others join your match",
            fontFamily = CyberBodyFont,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = CyberText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
          )
          CyberPillChipsRow(
            options = listOf("Nobody" to "Don't Allow", "Friends" to "Friends Only", "Everyone" to "All Players"),
            selectedValue = data.allowPlayersToFollowInMatch,
            onSelect = { onUpdate(data.copy(allowPlayersToFollowInMatch = it)) },
            testTagPrefix = "acc_follow",
          )
        }

        Spacer(modifier = Modifier.height(2.dp))

        // 6. Network
        CyberSectionHeader("Network")

        AccountSwitchRow(
          title = "Network Boost",
          checked = data.networkOptimization,
          showHelpIcon = true,
          showHelpBanner = activeHelpId == "net_opt",
          helpText = "Enables high-frequency squad sync (35ms pose tick & lobby OPT indicator) for smoother low-latency movement.",
          onToggleHelp = { activeHelpId = if (activeHelpId == "net_opt") null else "net_opt" },
          testTagPrefix = "acc_net_opt",
          onCheckedChange = { onUpdate(data.copy(networkOptimization = it)) },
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

      val toast = feedbackToast
      if (toast != null) {
        Box(
          modifier =
            Modifier.align(Alignment.TopCenter)
              .padding(top = 4.dp)
              .cyberGlassPanel(cutPx = 8f, highlighted = true, fillColor = Color(0xE8081428))
              .padding(horizontal = 12.dp, vertical = 4.dp)
              .testTag("account_basic_feedback_toast"),
        ) {
          Text(
            text = toast,
            fontFamily = CyberBodyFont,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = CyberText,
          )
        }
      }
    }

    // Bottom Pinned Footer Bar — keeps Google Play Games branding, Terms of Service, Privacy Policy, Delete Account
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
    ) {
      Text(
        text = "Delete Account",
        fontFamily = CyberBodyFont,
        fontSize = 10.5.sp,
        color = CyberMagenta,
        textDecoration = TextDecoration.Underline,
        modifier =
          Modifier.clickable { dialogKind = AccountBasicDialogKind.DELETE_ACCOUNT }
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag("acc_delete_account_link"),
      )

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = if (data.playGamesConnected) "Play Games Linked" else "Connect with Play Games",
          fontFamily = CyberBodyFont,
          fontSize = 10.5.sp,
          color = if (data.playGamesConnected) CyberCyan else CyberTextMuted,
          textDecoration = TextDecoration.Underline,
          modifier =
            Modifier.clickable { dialogKind = AccountBasicDialogKind.PLAY_GAMES }
              .padding(vertical = 4.dp)
              .testTag("acc_play_games_link"),
        )
        Text(
          text = "Terms of Service",
          fontFamily = CyberBodyFont,
          fontSize = 10.5.sp,
          color = CyberTextMuted,
          textDecoration = TextDecoration.Underline,
          modifier =
            Modifier.clickable { dialogKind = AccountBasicDialogKind.TERMS_OF_SERVICE }
              .padding(vertical = 4.dp)
              .testTag("acc_tos_link"),
        )
        Text(
          text = "Privacy Policy",
          fontFamily = CyberBodyFont,
          fontSize = 10.5.sp,
          color = CyberTextMuted,
          textDecoration = TextDecoration.Underline,
          modifier =
            Modifier.clickable { dialogKind = AccountBasicDialogKind.PRIVACY_POLICY }
              .padding(vertical = 4.dp)
              .testTag("acc_privacy_link"),
        )
        CyberActionButton(
          label = "Help & Support",
          onClick = { dialogKind = AccountBasicDialogKind.CUSTOMER_SERVICE },
          accentColor = CyberCyan,
          testTagName = "acc_customer_service_btn",
          modifier = Modifier.height(27.dp),
        )
      }
    }
  }

  AccountBasicModalHost(
    dialogKind = dialogKind,
    data = data,
    displayName = displayName,
    loginHistoryEntries = loginHistoryEntries,
    pendingAgeRange = pendingAgeRange,
    onUpdate = onUpdate,
    onDeleteAccountConfirm = onDeleteAccount,
    onShowFeedback = { feedbackToast = it },
    onDismiss = { dialogKind = AccountBasicDialogKind.NONE },
  )
}

@Composable
private fun AccountHelpSquareBadge(
  onClick: () -> Unit,
  testTagName: String,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(18.dp)
        .clip(RoundedCornerShape(4.dp))
        .background(CyberCyan.copy(alpha = 0.20f))
        .border(0.8.dp, CyberCyan.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
        .clickable(onClick = onClick)
        .testTag(testTagName),
  ) {
    Text(
      text = "?",
      fontFamily = CyberTitleFont,
      fontWeight = FontWeight.Bold,
      fontSize = 9.5.sp,
      color = CyberCyan,
    )
  }
}

@Composable
private fun AccountHelpBanner(
  visible: Boolean,
  text: String,
) {
  AnimatedVisibility(visible = visible && text.isNotBlank()) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .cyberGlassPanel(cutPx = 8f, fillColor = Color(0xDC061329))
          .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
      Text(
        text = text,
        fontFamily = CyberBodyFont,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        color = CyberTextMuted,
      )
    }
  }
}

@Composable
private fun AccountSwitchRow(
  title: String,
  checked: Boolean,
  testTagPrefix: String,
  showHelpIcon: Boolean = false,
  showHelpBanner: Boolean = false,
  helpText: String = "",
  onToggleHelp: () -> Unit = {},
  onCheckedChange: (Boolean) -> Unit,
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
        AccountHelpSquareBadge(onClick = onToggleHelp, testTagName = "${testTagPrefix}_help")
        Spacer(modifier = Modifier.width(8.dp))
      }
      CyberToggleSwitch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        testTagName = testTagPrefix,
      )
    }
    AccountHelpBanner(visible = showHelpBanner, text = helpText)
  }
}

@Composable
private fun GoogleGEmblem(modifier: Modifier = Modifier) {
  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier.clip(CircleShape).background(Color.White),
  ) {
    Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
      val stroke = Stroke(width = size.minDimension * 0.22f, cap = StrokeCap.Butt)
      val arcSize = Size(size.width, size.height)
      drawArc(color = Color(0xFFEA4335), startAngle = 205f, sweepAngle = 115f, useCenter = false, size = arcSize, style = stroke)
      drawArc(color = Color(0xFFFBBC05), startAngle = 135f, sweepAngle = 70f, useCenter = false, size = arcSize, style = stroke)
      drawArc(color = Color(0xFF34A853), startAngle = 45f, sweepAngle = 90f, useCenter = false, size = arcSize, style = stroke)
      drawArc(color = Color(0xFF4285F4), startAngle = -5f, sweepAngle = 55f, useCenter = false, size = arcSize, style = stroke)
      drawLine(
        color = Color(0xFF4285F4),
        start = Offset(size.width * 0.50f, size.height * 0.50f),
        end = Offset(size.width * 0.96f, size.height * 0.50f),
        strokeWidth = size.minDimension * 0.20f,
      )
    }
  }
}
