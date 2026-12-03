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
import androidx.compose.foundation.layout.fillMaxHeight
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
import com.example.ui.theme.TacticalCondensedFontFamily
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
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier =
          Modifier.fillMaxSize()
            .verticalScroll(scrollState)
            .padding(top = 4.dp, bottom = 14.dp),
      ) {
        // 1. ACCOUNT HEADER + SECURITY LEVEL + Account FAQs >>
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth().padding(top = 1.dp, bottom = 2.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
          ) {
            Box(modifier = Modifier.width(3.dp).height(14.dp).background(SettingsGoldAmber))
            Text(
              text = "ACCOUNT",
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Bold,
              fontSize = 13.sp,
              letterSpacing = 0.6.sp,
              color = Color(0xFFF3F6FA),
            )
            Text(
              text = "SECURITY LEVEL",
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 10.sp,
              color = Color(0xFF9EA6B8),
              modifier = Modifier.padding(start = 2.dp),
            )
            val bars = data.securityLevelBars()
            Row(horizontalArrangement = Arrangement.spacedBy(2.5.dp)) {
              for (idx in 0 until 3) {
                Box(
                  modifier =
                    Modifier.width(5.dp)
                      .height(10.dp)
                      .background(if (idx < bars) SettingsGoldAmber else Color(0xFF454A54))
                )
              }
            }
            AccountHelpSquareBadge(
              onClick = {
                activeHelpId = if (activeHelpId == "sec_level") null else "sec_level"
              },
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
              tint = SettingsGoldAmber,
              modifier = Modifier.size(13.dp),
            )
            Text(
              text = "Account FAQs >>",
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold,
              color = SettingsGoldAmber,
              textDecoration = TextDecoration.Underline,
            )
          }
        }

        AccountHelpBanner(
          visible = activeHelpId == "sec_level",
          text =
            "Security Level (${data.securityLevelBars()}/3): Google Sign-In is active (2 bars). Bind a Recovery email or Connect Play Games to reach 3/3.",
        )

        // Status: G NS☞RAFTAR√② + [Login History]
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .background(Color(0xB8181416), RoundedCornerShape(2.dp))
              .border(0.5.dp, Color(0x22FFFFFF), RoundedCornerShape(2.dp))
              .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
          Text(
            text = "Status:",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFFEDF1F7),
          )
          Spacer(modifier = Modifier.width(8.dp))
          GoogleGEmblem(modifier = Modifier.size(17.dp))
          Spacer(modifier = Modifier.width(7.dp))
          Text(
            text = displayName,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFFF3F6FA),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          AccountLightActionButton(
            label = "Login History",
            widthDp = 88,
            onClick = { dialogKind = AccountBasicDialogKind.LOGIN_HISTORY },
            testTagName = "acc_login_history_btn",
          )
        }

        // Recovery email: Not bound + [Bind 👍]
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .background(Color(0xB8181416), RoundedCornerShape(2.dp))
              .border(0.5.dp, Color(0x22FFFFFF), RoundedCornerShape(2.dp))
              .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
          Text(
            text = "Recovery email:",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFFEDF1F7),
          )
          Spacer(modifier = Modifier.width(6.dp))
          val isBound = data.recoveryEmail.isNotBlank()
          Text(
            text = if (isBound) data.recoveryEmail else "Not bound",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isBound) Color(0xFFEDF1F7) else SettingsGoldAmber,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Box(contentAlignment = Alignment.TopEnd) {
            AccountLightActionButton(
              label = if (isBound) "Bound" else "Bind",
              widthDp = 88,
              onClick = { dialogKind = AccountBasicDialogKind.BIND_EMAIL },
              testTagName = "acc_bind_email_btn",
            )
            if (!isBound) {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.offset(x = 3.dp, y = (-4).dp)
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFF8C00)),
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

        // 2. PROTECTION OF MINORS
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth().padding(top = 1.dp, bottom = 2.dp),
        ) {
          Box(modifier = Modifier.width(3.dp).height(14.dp).background(SettingsGoldAmber))
          Text(
            text = "PROTECTION OF MINORS",
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            letterSpacing = 0.6.sp,
            color = Color(0xFFF3F6FA),
          )
          Text(
            text = "You may change your setting once every 30 days.",
            fontSize = 10.sp,
            color = Color(0xFFB3BAC8),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        // Age range -> [ Below 18 ⌄ | 18 or above ]
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .background(Color(0xB8181416), RoundedCornerShape(2.dp))
              .border(0.5.dp, Color(0x22FFFFFF), RoundedCornerShape(2.dp))
              .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
          Text(
            text = "Age range",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFFEDF1F7),
            modifier = Modifier.weight(1f),
          )
          val isBelow18 = data.ageRange == "Below 18"
          Box(
            modifier =
              Modifier.width(172.dp)
                .border(0.8.dp, Color(0x66FFFFFF), RoundedCornerShape(1.5.dp))
                .background(Color(0xCC12141B), RoundedCornerShape(1.5.dp)),
          ) {
            Row(modifier = Modifier.fillMaxWidth().height(26.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier =
                  Modifier.weight(1f)
                    .fillMaxHeight()
                    .background(if (isBelow18) Color(0xFFE7EAEF) else Color(0xFF141720))
                    .clickable {
                      val thirtyDaysMs = 30L * 24L * 60L * 60L * 1000L
                      val elapsed = System.currentTimeMillis() - data.ageRangeLastChangedMs
                      if (data.ageRange != "Below 18") {
                        if (data.ageRangeLastChangedMs > 0L && elapsed < thirtyDaysMs) {
                          val daysLeft = ((thirtyDaysMs - elapsed) / (24L * 60L * 60L * 1000L)).coerceAtLeast(1L)
                          feedbackToast = "Age setting locked for $daysLeft more day(s)"
                        } else {
                          pendingAgeRange = "Below 18"
                          dialogKind = AccountBasicDialogKind.AGE_CONFIRM
                        }
                      }
                    }
                    .testTag("acc_age_below_18"),
              ) {
                Text(
                  text = "Below 18",
                  fontSize = 10.5.sp,
                  fontWeight = if (isBelow18) FontWeight.Bold else FontWeight.Medium,
                  color = if (isBelow18) Color(0xFF1A1C22) else Color(0xFFDCE2EE),
                )
                Icon(
                  imageVector = Icons.Filled.KeyboardArrowDown,
                  contentDescription = null,
                  tint = if (isBelow18) Color(0xFF1A1C22) else Color(0xFFDCE2EE),
                  modifier = Modifier.size(13.dp),
                )
              }
              Box(modifier = Modifier.width(0.8.dp).fillMaxHeight().background(Color(0x55FFFFFF)))
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.weight(1f)
                    .fillMaxHeight()
                    .background(if (!isBelow18) Color(0xFFE7EAEF) else Color(0xFF141720))
                    .clickable {
                      val thirtyDaysMs = 30L * 24L * 60L * 60L * 1000L
                      val elapsed = System.currentTimeMillis() - data.ageRangeLastChangedMs
                      if (data.ageRange != "18 or above") {
                        if (data.ageRangeLastChangedMs > 0L && elapsed < thirtyDaysMs) {
                          val daysLeft = ((thirtyDaysMs - elapsed) / (24L * 60L * 60L * 1000L)).coerceAtLeast(1L)
                          feedbackToast = "Age setting locked for $daysLeft more day(s)"
                        } else {
                          pendingAgeRange = "18 or above"
                          dialogKind = AccountBasicDialogKind.AGE_CONFIRM
                        }
                      }
                    }
                    .testTag("acc_age_above_18"),
              ) {
                Text(
                  text = "18 or above",
                  fontSize = 10.5.sp,
                  fontWeight = if (!isBelow18) FontWeight.Bold else FontWeight.Medium,
                  color = if (!isBelow18) Color(0xFF1A1C22) else Color(0xFFDCE2EE),
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // 3. LANGUAGE
        AccountSectionHeader("LANGUAGE")
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier =
            Modifier.fillMaxWidth(0.41f)
              .background(Color(0xB8181416), RoundedCornerShape(2.dp))
              .border(0.5.dp, Color(0x28FFFFFF), RoundedCornerShape(2.dp))
              .clickable { dialogKind = AccountBasicDialogKind.LANGUAGE_PICKER }
              .padding(horizontal = 10.dp, vertical = 8.dp)
              .testTag("acc_language_picker"),
        ) {
          Text(
            text = data.appLanguage,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFFF3F6FA),
          )
          Icon(
            imageVector = Icons.Filled.SwapHoriz,
            contentDescription = "Change Language",
            tint = Color(0xFFF3F6FA),
            modifier = Modifier.size(16.dp),
          )
        }

        Spacer(modifier = Modifier.height(2.dp))

        // 4. TOOLS
        AccountSectionHeader("TOOLS")

        // Settings Sync [✓] [?] [Upload] [Download]
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .background(Color(0xB8181416), RoundedCornerShape(2.dp))
                .border(0.5.dp, Color(0x22FFFFFF), RoundedCornerShape(2.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.weight(1f),
            ) {
              Text(
                text = "Settings Sync",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFFEDF1F7),
              )
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.size(15.dp)
                    .clip(CircleShape)
                    .border(1.1.dp, SettingsGoldAmber, CircleShape),
              ) {
                Icon(
                  imageVector = Icons.Filled.Check,
                  contentDescription = "Sync Ready",
                  tint = SettingsGoldAmber,
                  modifier = Modifier.size(10.dp),
                )
              }
            }
            AccountHelpSquareBadge(
              onClick = {
                activeHelpId = if (activeHelpId == "settings_sync") null else "settings_sync"
              },
              testTagName = "acc_settings_sync_help",
            )
            Spacer(modifier = Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              AccountLightActionButton(
                label = "Upload",
                widthDp = 82,
                onClick = { feedbackToast = onUploadSettingsSync() },
                testTagName = "acc_sync_upload_btn",
              )
              AccountLightActionButton(
                label = "Download",
                widthDp = 82,
                onClick = {
                  val (restored, msg) = onDownloadSettingsSync()
                  if (restored != null) onUpdate(restored)
                  feedbackToast = msg
                },
                testTagName = "acc_sync_download_btn",
              )
            }
          }
          AccountHelpBanner(
            visible = activeHelpId == "settings_sync",
            text =
              "Upload saves your current HUD, sensitivity, graphics, sound, and visibility preferences to backup storage. Download restores the last uploaded configuration.",
          )
        }

        // Auto-Upload Setting -> [ Off | On ]
        AccountBinaryToggleRow(
          title = "Auto-Upload Setting",
          leftLabel = "Off",
          rightLabel = "On",
          rightSelected = data.autoUploadSetting,
          testTagPrefix = "acc_auto_upload",
          onSelectRight = { enabled ->
            onUpdate(data.copy(autoUploadSetting = enabled))
            if (enabled) feedbackToast = onUploadSettingsSync()
          },
        )

        // Browser Cache -> [ Clear ]
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .background(Color(0xB8181416), RoundedCornerShape(2.dp))
              .border(0.5.dp, Color(0x22FFFFFF), RoundedCornerShape(2.dp))
              .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
          Text(
            text = "Browser Cache",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFFEDF1F7),
            modifier = Modifier.weight(1f),
          )
          AccountLightActionButton(
            label = "Clear",
            widthDp = 84,
            onClick = { feedbackToast = onClearBrowserCache() },
            testTagName = "acc_clear_cache_btn",
          )
        }

        // Report Network Issues [?] [ Report ]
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
              text = "Report Network Issues",
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Medium,
              color = Color(0xFFEDF1F7),
              modifier = Modifier.weight(1f),
            )
            AccountHelpSquareBadge(
              onClick = {
                activeHelpId = if (activeHelpId == "report_net") null else "report_net"
              },
              testTagName = "acc_report_net_help",
            )
            Spacer(modifier = Modifier.width(8.dp))
            AccountLightActionButton(
              label = "Report",
              widthDp = 84,
              onClick = { feedbackToast = onReportNetworkIssues() },
              testTagName = "acc_report_net_btn",
            )
          }
          AccountHelpBanner(
            visible = activeHelpId == "report_net",
            text =
              "Runs an instant network & voice transport diagnostic on your current connection and logs latency/ping telemetry.",
          )
        }

        Spacer(modifier = Modifier.height(2.dp))

        // 5. VISIBILITY
        AccountSectionHeader("VISIBILITY")

        AccountBinaryToggleRow(
          title = "Allow Friends to Spectate",
          leftLabel = "Off",
          rightLabel = "On",
          rightSelected = data.allowFriendsToSpectate,
          showHelpIcon = true,
          showHelpBanner = activeHelpId == "spectate",
          helpText =
            "When On, friends in your Lobby list can spectate your live ranked matches.",
          onToggleHelp = {
            activeHelpId = if (activeHelpId == "spectate") null else "spectate"
          },
          testTagPrefix = "acc_spectate",
          onSelectRight = { enabled ->
            onUpdate(data.copy(allowFriendsToSpectate = enabled))
          },
        )

        AccountBinaryToggleRow(
          title = "Allow Others to View Role",
          leftLabel = "Private",
          rightLabel = "Public",
          rightSelected = data.allowOthersToViewRole,
          testTagPrefix = "acc_view_role",
          onSelectRight = { isPublic ->
            onUpdate(data.copy(allowOthersToViewRole = isPublic))
          },
        )

        // Allow other players to follow you in-match -> [ Don't Allow | Friends Only | All Players ]
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .background(Color(0xB8181416), RoundedCornerShape(2.dp))
              .border(0.5.dp, Color(0x22FFFFFF), RoundedCornerShape(2.dp))
              .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
          Text(
            text = "Allow other players to follow you in-match",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFFEDF1F7),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
          )
          val options = listOf("Don't Allow", "Friends Only", "All Players")
          Box(
            modifier =
              Modifier.width(246.dp)
                .border(0.8.dp, Color(0x66FFFFFF), RoundedCornerShape(1.5.dp))
                .background(Color(0xCC12141B), RoundedCornerShape(1.5.dp)),
          ) {
            Row(modifier = Modifier.fillMaxWidth().height(26.dp)) {
              options.forEachIndexed { idx, opt ->
                val isSel = data.allowPlayersToFollowInMatch == opt
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.weight(1f)
                      .fillMaxHeight()
                      .background(if (isSel) Color(0xFFE7EAEF) else Color(0xFF141720))
                      .clickable {
                        onUpdate(data.copy(allowPlayersToFollowInMatch = opt))
                      }
                      .testTag("acc_follow_${idx}"),
                ) {
                  Text(
                    text = opt,
                    fontSize = 9.8.sp,
                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSel) Color(0xFF1A1C22) else Color(0xFFDCE2EE),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                if (idx < options.lastIndex) {
                  Box(modifier = Modifier.width(0.8.dp).fillMaxHeight().background(Color(0x55FFFFFF)))
                }
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // 6. NETWORK SETTING
        AccountSectionHeader("NETWORK SETTING")

        AccountBinaryToggleRow(
          title = "Optimization",
          leftLabel = "Off",
          rightLabel = "On",
          rightSelected = data.networkOptimization,
          showHelpIcon = true,
          showHelpBanner = activeHelpId == "net_opt",
          helpText =
            "Enables dual-path high-frequency squad sync (35ms pose tick & lobby OPT indicator) for smoother low-latency movement.",
          onToggleHelp = {
            activeHelpId = if (activeHelpId == "net_opt") null else "net_opt"
          },
          testTagPrefix = "acc_net_opt",
          onSelectRight = { enabled ->
            onUpdate(data.copy(networkOptimization = enabled))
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

      val toast = feedbackToast
      if (toast != null) {
        Box(
          modifier =
            Modifier.align(Alignment.TopCenter)
              .padding(top = 4.dp)
              .background(Color(0xEC12141B), RoundedCornerShape(2.dp))
              .border(0.9.dp, SettingsGoldAmber, RoundedCornerShape(2.dp))
              .padding(horizontal = 12.dp, vertical = 4.dp)
              .testTag("account_basic_feedback_toast"),
        ) {
          Text(
            text = toast,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFFF3F6FA),
          )
        }
      }
    }

    // Bottom Pinned Footer Bar matching screenshot
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
    ) {
      Text(
        text = "Delete Account",
        fontSize = 10.sp,
        color = Color(0xFFCBD2DF),
        textDecoration = TextDecoration.Underline,
        modifier =
          Modifier.clickable { dialogKind = AccountBasicDialogKind.DELETE_ACCOUNT }
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag("acc_delete_account_link"),
      )

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = if (data.playGamesConnected) "Play Games Linked" else "Connect with Play Games",
          fontSize = 10.sp,
          color = if (data.playGamesConnected) SettingsGoldAmber else Color(0xFFD5DCE8),
          textDecoration = TextDecoration.Underline,
          modifier =
            Modifier.clickable { dialogKind = AccountBasicDialogKind.PLAY_GAMES }
              .padding(vertical = 4.dp)
              .testTag("acc_play_games_link"),
        )
        Text(
          text = "Terms of Service",
          fontSize = 10.sp,
          color = Color(0xFFD5DCE8),
          textDecoration = TextDecoration.Underline,
          modifier =
            Modifier.clickable { dialogKind = AccountBasicDialogKind.TERMS_OF_SERVICE }
              .padding(vertical = 4.dp)
              .testTag("acc_tos_link"),
        )
        Text(
          text = "Privacy Policy",
          fontSize = 10.sp,
          color = Color(0xFFD5DCE8),
          textDecoration = TextDecoration.Underline,
          modifier =
            Modifier.clickable { dialogKind = AccountBasicDialogKind.PRIVACY_POLICY }
              .padding(vertical = 4.dp)
              .testTag("acc_privacy_link"),
        )
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.height(27.dp)
              .clip(RoundedCornerShape(1.5.dp))
              .background(Color(0xFFE7EAEF))
              .clickable { dialogKind = AccountBasicDialogKind.CUSTOMER_SERVICE }
              .padding(horizontal = 12.dp)
              .testTag("acc_customer_service_btn"),
        ) {
          Text(
            text = "CUSTOMER SERVICE",
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.5.sp,
            color = Color(0xFF1A1C22),
          )
        }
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
private fun AccountSectionHeader(title: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth().padding(top = 1.dp, bottom = 2.dp),
  ) {
    Box(modifier = Modifier.width(3.dp).height(14.dp).background(SettingsGoldAmber))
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
private fun AccountHelpSquareBadge(
  onClick: () -> Unit,
  testTagName: String,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(18.dp)
        .clip(RoundedCornerShape(2.dp))
        .background(Color(0xFF8C929C))
        .clickable(onClick = onClick)
        .testTag(testTagName),
  ) {
    Text(
      text = "?",
      fontWeight = FontWeight.ExtraBold,
      fontSize = 11.sp,
      color = Color(0xFF171A21),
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
          .clip(RoundedCornerShape(2.dp))
          .background(Color(0xD91A2030))
          .border(0.8.dp, SettingsGoldAmber.copy(alpha = 0.65f), RoundedCornerShape(2.dp))
          .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
      Text(
        text = text,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        color = Color(0xFFE3E8F2),
      )
    }
  }
}

@Composable
private fun AccountLightActionButton(
  label: String,
  widthDp: Int,
  onClick: () -> Unit,
  testTagName: String,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.width(widthDp.dp)
        .height(26.dp)
        .clip(RoundedCornerShape(1.5.dp))
        .background(Color(0xFFE7EAEF))
        .clickable(onClick = onClick)
        .testTag(testTagName),
  ) {
    Text(
      text = label,
      fontSize = 10.5.sp,
      fontWeight = FontWeight.SemiBold,
      color = Color(0xFF1A1C22),
      maxLines = 1,
    )
  }
}

@Composable
private fun AccountBinaryToggleRow(
  title: String,
  leftLabel: String,
  rightLabel: String,
  rightSelected: Boolean,
  testTagPrefix: String,
  showHelpIcon: Boolean = false,
  showHelpBanner: Boolean = false,
  helpText: String = "",
  onToggleHelp: () -> Unit = {},
  onSelectRight: (Boolean) -> Unit,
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
        AccountHelpSquareBadge(onClick = onToggleHelp, testTagName = "${testTagPrefix}_help")
        Spacer(modifier = Modifier.width(8.dp))
      }
      Box(
        modifier =
          Modifier.width(172.dp)
            .border(0.8.dp, Color(0x66FFFFFF), RoundedCornerShape(1.5.dp))
            .background(Color(0xCC12141B), RoundedCornerShape(1.5.dp)),
      ) {
        Row(modifier = Modifier.fillMaxWidth().height(26.dp)) {
          val leftSel = !rightSelected
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.weight(1f)
                .fillMaxHeight()
                .background(if (leftSel) Color(0xFFE7EAEF) else Color(0xFF141720))
                .clickable { onSelectRight(false) }
                .testTag("${testTagPrefix}_left"),
          ) {
            Text(
              text = leftLabel,
              fontSize = 10.5.sp,
              fontWeight = if (leftSel) FontWeight.Bold else FontWeight.Medium,
              color = if (leftSel) Color(0xFF1A1C22) else Color(0xFFDCE2EE),
            )
          }
          Box(modifier = Modifier.width(0.8.dp).fillMaxHeight().background(Color(0x55FFFFFF)))
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.weight(1f)
                .fillMaxHeight()
                .background(if (rightSelected) Color(0xFFE7EAEF) else Color(0xFF141720))
                .clickable { onSelectRight(true) }
                .testTag("${testTagPrefix}_right"),
          ) {
            Text(
              text = rightLabel,
              fontSize = 10.5.sp,
              fontWeight = if (rightSelected) FontWeight.Bold else FontWeight.Medium,
              color = if (rightSelected) Color(0xFF1A1C22) else Color(0xFFDCE2EE),
            )
          }
        }
      }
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
      drawArc(
        color = Color(0xFFEA4335),
        startAngle = 205f,
        sweepAngle = 115f,
        useCenter = false,
        size = arcSize,
        style = stroke,
      )
      drawArc(
        color = Color(0xFFFBBC05),
        startAngle = 135f,
        sweepAngle = 70f,
        useCenter = false,
        size = arcSize,
        style = stroke,
      )
      drawArc(
        color = Color(0xFF34A853),
        startAngle = 45f,
        sweepAngle = 90f,
        useCenter = false,
        size = arcSize,
        style = stroke,
      )
      drawArc(
        color = Color(0xFF4285F4),
        startAngle = -5f,
        sweepAngle = 55f,
        useCenter = false,
        size = arcSize,
        style = stroke,
      )
      drawLine(
        color = Color(0xFF4285F4),
        start = Offset(size.width * 0.50f, size.height * 0.50f),
        end = Offset(size.width * 0.96f, size.height * 0.50f),
        strokeWidth = size.minDimension * 0.20f,
      )
    }
  }
}
