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
              "Google Sign-In grants 2/3 bars. Linking a Recovery Email or connecting Play Games upgrades your account to 3/3 bars.",
            "How does Cloud Settings work?" to
              "Use Save to back up your Layout, Aim Speed, Visuals, Audio, and Privacy settings, or Restore to bring them back anytime.",
            "Why is Age group locked for 30 days?" to
              "Under Age & Safety compliance, age verification changes have a 30-day cooldown between updates.",
          )
        faqs.forEach { (q, a) ->
          Column(
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier =
              Modifier.fillMaxWidth()
                .cyberGlassPanel(cutPx = 8f, fillColor = Color(0xCC0A162C))
                .padding(10.dp),
          ) {
            Text(text = q, fontFamily = CyberBodyFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = CyberCyan)
            Text(text = a, fontFamily = CyberBodyFont, fontSize = 11.sp, lineHeight = 14.sp, color = CyberTextMuted)
          }
        }
      }
    }

    AccountBasicDialogKind.LOGIN_HISTORY -> {
      AccountModalShell(title = "LOGIN HISTORY · $displayName", onDismiss = onDismiss) {
        Text(
          text = "Recent authenticated sessions on this device:",
          fontFamily = CyberBodyFont,
          fontSize = 11.sp,
          color = CyberTextMuted,
        )
        loginHistoryEntries.forEachIndexed { idx, entry ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier =
              Modifier.fillMaxWidth()
                .cyberGlassPanel(cutPx = 8f, highlighted = idx == 0, fillColor = Color(0xCC0A162C))
                .padding(horizontal = 10.dp, vertical = 8.dp),
          ) {
            Box(
              modifier =
                Modifier.size(8.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .background(if (idx == 0) CyberCyan else CyberTextMuted.copy(alpha = 0.6f)),
            )
            Text(text = entry, fontFamily = CyberBodyFont, fontSize = 11.5.sp, color = CyberText)
          }
        }
      }
    }

    AccountBasicDialogKind.BIND_EMAIL -> {
      var emailDraft by remember(data.recoveryEmail) { mutableStateOf(data.recoveryEmail) }
      var errorMsg by remember { mutableStateOf<String?>(null) }
      AccountModalShell(title = "LINK RECOVERY EMAIL", onDismiss = onDismiss) {
        Text(
          text = "Link a recovery email to boost Security Level to 3/3 and protect your account.",
          fontFamily = CyberBodyFont,
          fontSize = 11.5.sp,
          lineHeight = 15.sp,
          color = CyberTextMuted,
        )
        OutlinedTextField(
          value = emailDraft,
          onValueChange = {
            emailDraft = it.trim()
            errorMsg = null
          },
          singleLine = true,
          placeholder = { Text("player@example.com", fontFamily = CyberBodyFont, fontSize = 12.sp, color = CyberTextMuted) },
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = CyberCyan,
              unfocusedBorderColor = CyberCyanBorder,
              focusedTextColor = CyberText,
              unfocusedTextColor = CyberText,
            ),
          modifier = Modifier.fillMaxWidth().testTag("bind_email_input"),
        )
        if (errorMsg != null) {
          Text(text = errorMsg!!, fontFamily = CyberBodyFont, fontSize = 10.5.sp, color = CyberMagenta)
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
          modifier = Modifier.fillMaxWidth(),
        ) {
          if (data.recoveryEmail.isNotBlank()) {
            CyberActionButton(
              label = "Unlink",
              onClick = {
                onUpdate(data.copy(recoveryEmail = ""))
                onShowFeedback("Recovery email unbound")
                onDismiss()
              },
              accentColor = CyberCyan,
            )
          }
          CyberActionButton(
            label = "Link Email",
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
            accentColor = CyberCyan,
            filled = true,
            testTagName = "bind_email_confirm",
          )
        }
      }
    }

    AccountBasicDialogKind.AGE_CONFIRM -> {
      AccountModalShell(title = "AGE & SAFETY", onDismiss = onDismiss) {
        Text(
          text = "Switch Age group to \"$pendingAgeRange\"? You may change your setting once every 30 days.",
          fontFamily = CyberBodyFont,
          fontSize = 12.sp,
          lineHeight = 16.sp,
          color = CyberText,
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
          modifier = Modifier.fillMaxWidth(),
        ) {
          CyberActionButton(label = "Cancel", onClick = onDismiss, accentColor = CyberCyan)
          CyberActionButton(
            label = "Confirm",
            onClick = {
              onUpdate(
                data.copy(
                  ageRange = pendingAgeRange,
                  ageRangeLastChangedMs = System.currentTimeMillis(),
                )
              )
              onShowFeedback("Age group set to $pendingAgeRange")
              onDismiss()
            },
            accentColor = CyberCyan,
            filled = true,
          )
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
                .cyberGlassPanel(cutPx = 8f, highlighted = selected, fillColor = Color(0xCC0A162C))
                .clickable {
                  onUpdate(data.copy(appLanguage = lang))
                  onShowFeedback("Language switched to $lang")
                  onDismiss()
                }
                .padding(horizontal = 10.dp, vertical = 8.dp),
          ) {
            Column {
              Text(text = lang, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = CyberText)
              Text(text = subtitle, fontFamily = CyberBodyFont, fontSize = 10.sp, color = CyberTextMuted)
            }
            if (selected) {
              Icon(Icons.Filled.Check, contentDescription = null, tint = CyberMagenta, modifier = Modifier.size(16.dp))
            }
          }
        }
      }
    }

    AccountBasicDialogKind.DELETE_ACCOUNT -> {
      AccountModalShell(title = "DELETE ACCOUNT", onDismiss = onDismiss) {
        Text(
          text = "This clears local saved settings, backups, and resets your local session profile on this device. Proceed?",
          fontFamily = CyberBodyFont,
          fontSize = 12.sp,
          lineHeight = 16.sp,
          color = Color(0xFFFFB2D9),
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
          modifier = Modifier.fillMaxWidth(),
        ) {
          CyberActionButton(label = "Keep Account", onClick = onDismiss, accentColor = CyberCyan)
          CyberActionButton(
            label = "Delete",
            onClick = {
              onDeleteAccountConfirm()
              onShowFeedback("Local account data reset")
              onDismiss()
            },
            accentColor = CyberMagenta,
            filled = true,
          )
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
          fontFamily = CyberBodyFont,
          fontSize = 12.sp,
          lineHeight = 16.sp,
          color = CyberText,
        )
        Row(
          horizontalArrangement = Arrangement.End,
          modifier = Modifier.fillMaxWidth(),
        ) {
          CyberActionButton(
            label = if (data.playGamesConnected) "Disconnect" else "Connect Play Games",
            onClick = {
              val next = !data.playGamesConnected
              onUpdate(data.copy(playGamesConnected = next))
              onShowFeedback(if (next) "Connected with Play Games" else "Play Games disconnected")
              onDismiss()
            },
            accentColor = CyberCyan,
            filled = true,
          )
        }
      }
    }

    AccountBasicDialogKind.TERMS_OF_SERVICE -> {
      AccountModalShell(title = "TERMS OF SERVICE", onDismiss = onDismiss) {
        Text(
          text =
            "1. Fair Play: Cheating, unauthorized third-party tools, or match manipulation violates tactical arena rules.\n" +
              "2. Age & Safety: Age group preferences help enforce safe regional play limits.\n" +
              "3. Account Security: Keep your Google account and Recovery Email updated.",
          fontFamily = CyberBodyFont,
          fontSize = 11.5.sp,
          lineHeight = 16.sp,
          color = CyberTextMuted,
        )
      }
    }

    AccountBasicDialogKind.PRIVACY_POLICY -> {
      AccountModalShell(title = "PRIVACY POLICY", onDismiss = onDismiss) {
        Text(
          text =
            "1. Privacy Controls: You control whether friends can spectate, others can view your profile, or players can join your match.\n" +
              "2. Cloud Settings & Cache: Configuration backups stay under your control and browser cache can be cleared anytime.\n" +
              "3. Voice & Squad Comms: Microphone access is only used when unmuted or Push-to-Talk is pressed.",
          fontFamily = CyberBodyFont,
          fontSize = 11.5.sp,
          lineHeight = 16.sp,
          color = CyberTextMuted,
        )
      }
    }

    AccountBasicDialogKind.CUSTOMER_SERVICE -> {
      var issueText by remember { mutableStateOf("") }
      AccountModalShell(title = "HELP & SUPPORT", onDismiss = onDismiss) {
        Text(
          text = "Submit an account, network, or match support ticket for $displayName:",
          fontFamily = CyberBodyFont,
          fontSize = 11.5.sp,
          color = CyberTextMuted,
        )
        OutlinedTextField(
          value = issueText,
          onValueChange = { if (it.length <= 160) issueText = it },
          minLines = 2,
          maxLines = 3,
          placeholder = { Text("Describe your issue...", fontFamily = CyberBodyFont, fontSize = 12.sp, color = CyberTextMuted) },
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = CyberCyan,
              unfocusedBorderColor = CyberCyanBorder,
              focusedTextColor = CyberText,
              unfocusedTextColor = CyberText,
            ),
          modifier = Modifier.fillMaxWidth(),
        )
        Row(
          horizontalArrangement = Arrangement.End,
          modifier = Modifier.fillMaxWidth(),
        ) {
          CyberActionButton(
            label = "Submit Ticket",
            onClick = {
              val ticketCode = (1000 + (System.currentTimeMillis() % 8999)).toInt()
              onShowFeedback("Support ticket #NS-$ticketCode submitted")
              onDismiss()
            },
            accentColor = CyberCyan,
            filled = true,
          )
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
          .cyberGlassPanel(cutPx = 14f, fillColor = Color(0xEE071326))
          .padding(14.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
          Box(modifier = Modifier.width(3.dp).height(14.dp).background(CyberCyan))
          Text(
            text = title,
            fontFamily = CyberTitleFont,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            letterSpacing = 0.9.sp,
            color = CyberCyan,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
          imageVector = Icons.Filled.Close,
          contentDescription = "Close dialog",
          tint = CyberText,
          modifier = Modifier.size(18.dp).clickable(onClick = onDismiss),
        )
      }
      Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(CyberCyan.copy(alpha = 0.25f)))
      Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
      ) {
        content()
      }
    }
  }
}
