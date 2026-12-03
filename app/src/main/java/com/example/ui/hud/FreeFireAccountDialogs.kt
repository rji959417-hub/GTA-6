package com.example.ui.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.TacticalCondensedFontFamily

internal enum class AccountBasicDialogKind {
  NONE,
  ACCOUNT_FAQS,
  LOGIN_HISTORY,
  BIND_EMAIL,
  AGE_CONFIRM,
  LANGUAGE_PICKER,
  DELETE_ACCOUNT,
  PLAY_GAMES,
  TERMS_OF_SERVICE,
  PRIVACY_POLICY,
  CUSTOMER_SERVICE,
}

internal val SUPPORTED_ACCOUNT_LANGUAGES =
  listOf(
    "English" to "Default International / India UI",
    "हिन्दी" to "Hindi · भारत क्षेत्रीय भाषा",
    "বাংলা" to "Bengali · বাংলা আঞ্চলিক ভাষা",
    "தமிழ்" to "Tamil · தமிழ் மொழி",
    "తెలుగు" to "Telugu · తెలుగు భాష",
  )

@Composable
internal fun AccountBasicModalHost(
  dialogKind: AccountBasicDialogKind,
  data: FreeFireSettingsData,
  displayName: String,
  loginHistoryEntries: List<String>,
  pendingAgeRange: String,
  onUpdate: (FreeFireSettingsData) -> Unit,
  onDeleteAccountConfirm: () -> Unit,
  onShowFeedback: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  when (dialogKind) {
    AccountBasicDialogKind.NONE -> Unit

    AccountBasicDialogKind.ACCOUNT_FAQS -> {
      AccountModalShell(title = "ACCOUNT FAQS", onDismiss = onDismiss) {
        val faqs =
          listOf(
            "How is Security Level calculated?" to
              "Google Sign-In grants 2/3 bars. Binding a Recovery Email or connecting Play Games upgrades your account to 3/3 bars.",
            "How does Settings Sync work?" to
              "Use Upload to back up your HUD, sensitivity, display, audio, and visibility settings, or Download to restore them anytime.",
            "Why is Age Range locked for 30 days?" to
              "Under Protection of Minors compliance, age verification changes have a 30-day cooldown between updates.",
          )
        faqs.forEach { (q, a) ->
          Column(
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xCC0D111A))
                .border(0.6.dp, Color(0x30FFFFFF), RoundedCornerShape(3.dp))
                .padding(10.dp),
          ) {
            Text(text = q, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = SettingsGoldAmber)
            Text(text = a, fontSize = 10.5.sp, lineHeight = 14.sp, color = Color(0xFFDCE2EE))
          }
        }
      }
    }

    AccountBasicDialogKind.LOGIN_HISTORY -> {
      AccountModalShell(title = "LOGIN HISTORY · $displayName", onDismiss = onDismiss) {
        Text(
          text = "Recent authenticated sessions on this device:",
          fontSize = 10.5.sp,
          color = Color(0xFFB5BECE),
        )
        loginHistoryEntries.forEachIndexed { idx, entry ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xCC0D111A))
                .border(
                  0.7.dp,
                  if (idx == 0) SettingsGoldAmber.copy(alpha = 0.7f) else Color(0x28FFFFFF),
                  RoundedCornerShape(3.dp),
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
          ) {
            Box(
              modifier =
                Modifier.size(8.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .background(if (idx == 0) Color(0xFF39D98A) else Color(0xFF8C929C)),
            )
            Text(text = entry, fontSize = 10.5.sp, color = Color(0xFFEDF1F7))
          }
        }
      }
    }

    AccountBasicDialogKind.BIND_EMAIL -> {
      var emailDraft by remember(data.recoveryEmail) { mutableStateOf(data.recoveryEmail) }
      var errorMsg by remember { mutableStateOf<String?>(null) }
      AccountModalShell(title = "BIND RECOVERY EMAIL", onDismiss = onDismiss) {
        Text(
          text = "Bind a recovery email to boost Security Level to 3/3 and protect your account.",
          fontSize = 10.5.sp,
          lineHeight = 14.sp,
          color = Color(0xFFD5DCE8),
        )
        OutlinedTextField(
          value = emailDraft,
          onValueChange = {
            emailDraft = it.trim()
            errorMsg = null
          },
          singleLine = true,
          placeholder = { Text("player@example.com", fontSize = 11.sp, color = Color(0xFF7D8596)) },
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = SettingsGoldAmber,
              unfocusedBorderColor = Color(0x55FFFFFF),
              focusedTextColor = Color.White,
              unfocusedTextColor = Color.White,
            ),
          modifier = Modifier.fillMaxWidth().testTag("bind_email_input"),
        )
        if (errorMsg != null) {
          Text(text = errorMsg!!, fontSize = 10.sp, color = Color(0xFFFF6B6B))
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
          modifier = Modifier.fillMaxWidth(),
        ) {
          if (data.recoveryEmail.isNotBlank()) {
            Button(
              onClick = {
                onUpdate(data.copy(recoveryEmail = ""))
                onShowFeedback("Recovery email unbound")
                onDismiss()
              },
              colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF282E3E), contentColor = Color.White),
              shape = RoundedCornerShape(3.dp),
            ) {
              Text("UNBIND", fontFamily = TacticalCondensedFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
          }
          Button(
            onClick = {
              val valid = emailDraft.contains("@") && emailDraft.contains(".") && emailDraft.length >= 5
              if (!valid) {
                errorMsg = "Enter a valid recovery email address"
              } else {
                onUpdate(data.copy(recoveryEmail = emailDraft))
                onShowFeedback("Recovery email bound: $emailDraft")
                onDismiss()
              }
            },
            colors = ButtonDefaults.buttonColors(containerColor = SettingsGoldAmber, contentColor = Color(0xFF141414)),
            shape = RoundedCornerShape(3.dp),
            modifier = Modifier.testTag("bind_email_confirm"),
          ) {
            Text("BIND EMAIL", fontFamily = TacticalCondensedFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
          }
        }
      }
    }

    AccountBasicDialogKind.AGE_CONFIRM -> {
      AccountModalShell(title = "PROTECTION OF MINORS", onDismiss = onDismiss) {
        Text(
          text = "Switch Age range to \"$pendingAgeRange\"? You may change your setting once every 30 days.",
          fontSize = 11.sp,
          lineHeight = 15.sp,
          color = Color(0xFFEDF1F7),
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Button(
            onClick = onDismiss,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF282E3E), contentColor = Color.White),
            shape = RoundedCornerShape(3.dp),
          ) {
            Text("CANCEL", fontFamily = TacticalCondensedFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
          }
          Button(
            onClick = {
              onUpdate(
                data.copy(
                  ageRange = pendingAgeRange,
                  ageRangeLastChangedMs = System.currentTimeMillis(),
                )
              )
              onShowFeedback("Age range set to $pendingAgeRange")
              onDismiss()
            },
            colors = ButtonDefaults.buttonColors(containerColor = SettingsGoldAmber, contentColor = Color(0xFF141414)),
            shape = RoundedCornerShape(3.dp),
          ) {
            Text("CONFIRM", fontFamily = TacticalCondensedFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
          }
        }
      }
    }

    AccountBasicDialogKind.LANGUAGE_PICKER -> {
      AccountModalShell(title = "SELECT LANGUAGE", onDismiss = onDismiss) {
        SUPPORTED_ACCOUNT_LANGUAGES.forEach { (lang, subtitle) ->
          val selected = data.appLanguage == lang
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(3.dp))
                .background(if (selected) Color(0x44FFAA00) else Color(0xCC0D111A))
                .border(
                  0.8.dp,
                  if (selected) SettingsGoldAmber else Color(0x28FFFFFF),
                  RoundedCornerShape(3.dp),
                )
                .clickable {
                  onUpdate(data.copy(appLanguage = lang))
                  onShowFeedback("Language switched to $lang")
                  onDismiss()
                }
                .padding(horizontal = 10.dp, vertical = 8.dp),
          ) {
            Column {
              Text(text = lang, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
              Text(text = subtitle, fontSize = 9.5.sp, color = Color(0xFFB5BECE))
            }
            if (selected) {
              Icon(Icons.Filled.Check, contentDescription = null, tint = SettingsGoldAmber, modifier = Modifier.size(16.dp))
            }
          }
        }
      }
    }

    AccountBasicDialogKind.DELETE_ACCOUNT -> {
      AccountModalShell(title = "DELETE ACCOUNT DATA", onDismiss = onDismiss) {
        Text(
          text = "This clears local saved settings, backups, and resets your local session profile on this device. Proceed?",
          fontSize = 11.sp,
          lineHeight = 15.sp,
          color = Color(0xFFFFB5B5),
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Button(
            onClick = onDismiss,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF282E3E), contentColor = Color.White),
            shape = RoundedCornerShape(3.dp),
          ) {
            Text("KEEP ACCOUNT", fontFamily = TacticalCondensedFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
          }
          Button(
            onClick = {
              onDeleteAccountConfirm()
              onShowFeedback("Local account data reset")
              onDismiss()
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD92B3A), contentColor = Color.White),
            shape = RoundedCornerShape(3.dp),
          ) {
            Text("DELETE", fontFamily = TacticalCondensedFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
          }
        }
      }
    }

    AccountBasicDialogKind.PLAY_GAMES -> {
      AccountModalShell(title = "GOOGLE PLAY GAMES", onDismiss = onDismiss) {
        Text(
          text =
            if (data.playGamesConnected) {
              "Your profile ($displayName) is currently linked with Google Play Games for cloud achievements & Security Level boost."
            } else {
              "Link $displayName with Google Play Games to sync progress and upgrade account Security Level."
            },
          fontSize = 11.sp,
          lineHeight = 15.sp,
          color = Color(0xFFEDF1F7),
        )
        Row(
          horizontalArrangement = Arrangement.End,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Button(
            onClick = {
              val next = !data.playGamesConnected
              onUpdate(data.copy(playGamesConnected = next))
              onShowFeedback(if (next) "Connected with Play Games" else "Play Games disconnected")
              onDismiss()
            },
            colors = ButtonDefaults.buttonColors(containerColor = SettingsGoldAmber, contentColor = Color(0xFF141414)),
            shape = RoundedCornerShape(3.dp),
          ) {
            Text(
              text = if (data.playGamesConnected) "DISCONNECT" else "CONNECT PLAY GAMES",
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.ExtraBold,
              fontSize = 11.sp,
            )
          }
        }
      }
    }

    AccountBasicDialogKind.TERMS_OF_SERVICE -> {
      AccountModalShell(title = "TERMS OF SERVICE", onDismiss = onDismiss) {
        Text(
          text =
            "1. Fair Play: Cheating, unauthorized third-party tools, or match manipulation violates tactical arena rules.\n" +
              "2. Protection of Minors: Age range preferences help enforce safe regional play limits.\n" +
              "3. Account Security: Keep your Google account and Recovery Email updated.",
          fontSize = 10.5.sp,
          lineHeight = 15.sp,
          color = Color(0xFFDCE2EE),
        )
      }
    }

    AccountBasicDialogKind.PRIVACY_POLICY -> {
      AccountModalShell(title = "PRIVACY POLICY", onDismiss = onDismiss) {
        Text(
          text =
            "1. Visibility Controls: You control whether friends can spectate, others can view your Role, or players can follow you in-match.\n" +
              "2. Settings Sync & Cache: Configuration backups stay under your control and browser cache can be cleared anytime.\n" +
              "3. Voice & Squad Chat: Microphone access is only used when unmuted or Push-To-Talk is pressed.",
          fontSize = 10.5.sp,
          lineHeight = 15.sp,
          color = Color(0xFFDCE2EE),
        )
      }
    }

    AccountBasicDialogKind.CUSTOMER_SERVICE -> {
      var issueText by remember { mutableStateOf("") }
      AccountModalShell(title = "CUSTOMER SERVICE", onDismiss = onDismiss) {
        Text(
          text = "Submit an account, network, or match support ticket for $displayName:",
          fontSize = 10.5.sp,
          color = Color(0xFFD5DCE8),
        )
        OutlinedTextField(
          value = issueText,
          onValueChange = { if (it.length <= 160) issueText = it },
          minLines = 2,
          maxLines = 3,
          placeholder = { Text("Describe your issue...", fontSize = 11.sp, color = Color(0xFF7D8596)) },
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = SettingsGoldAmber,
              unfocusedBorderColor = Color(0x55FFFFFF),
              focusedTextColor = Color.White,
              unfocusedTextColor = Color.White,
            ),
          modifier = Modifier.fillMaxWidth(),
        )
        Row(
          horizontalArrangement = Arrangement.End,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Button(
            onClick = {
              val ticketCode = (1000 + (System.currentTimeMillis() % 8999)).toInt()
              onShowFeedback("Support ticket #FF-$ticketCode submitted")
              onDismiss()
            },
            colors = ButtonDefaults.buttonColors(containerColor = SettingsGoldAmber, contentColor = Color(0xFF141414)),
            shape = RoundedCornerShape(3.dp),
          ) {
            Text("SUBMIT TICKET", fontFamily = TacticalCondensedFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
          }
        }
      }
    }
  }
}

@Composable
private fun AccountModalShell(
  title: String,
  onDismiss: () -> Unit,
  content: @Composable () -> Unit,
) {
  Dialog(onDismissRequest = onDismiss) {
    Column(
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier =
        Modifier.fillMaxWidth()
          .clip(RoundedCornerShape(4.dp))
          .background(Color(0xF5151926))
          .border(1.1.dp, SettingsGoldAmber.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
          .padding(14.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = title,
          fontFamily = TacticalCondensedFontFamily,
          fontWeight = FontWeight.ExtraBold,
          fontSize = 14.sp,
          color = SettingsGoldAmber,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
          imageVector = Icons.Filled.Close,
          contentDescription = "Close dialog",
          tint = Color(0xFFE4E9F2),
          modifier = Modifier.size(18.dp).clickable(onClick = onDismiss),
        )
      }
      Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0x33FFFFFF)))
      Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
      ) {
        content()
      }
    }
  }
}
