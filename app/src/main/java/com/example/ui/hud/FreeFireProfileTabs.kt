package com.example.ui.hud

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.game.state.ArmoryCatalog
import com.example.game.state.HudSnapshot
import com.example.ui.theme.TacticalCondensedFontFamily

internal enum class ProfileSidebarTab(
  val label: String,
  val hasChevron: Boolean = false,
) {
  GALLERY("GALLERY"),
  OVERVIEW("OVERVIEW", hasChevron = true),
  ROLE("ROLE", hasChevron = true),
  HISTORY("HISTORY"),
  WEAPON("WEAPON"),
  ALBUM("ALBUM", hasChevron = true),
  HONOR_SCORE("HONOR SCORE"),
  WISHLIST("WISHLIST"),
}

@Composable
internal fun ProfileSecondaryTabPanel(
  tab: ProfileSidebarTab,
  hud: HudSnapshot,
  likesCount: Int,
  isBattleRoyaleMode: Boolean,
  allowOthersToViewRole: Boolean = true,
  onToggleMode: () -> Unit,
  onOpenGunShop: () -> Unit,
  onOpenStyleShop: () -> Unit,
  onShowToast: (String) -> Unit,
  compact: Boolean,
  modifier: Modifier = Modifier,
) {
  val scrollState = rememberScrollState()
  Column(
    verticalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 9.dp),
    modifier =
      modifier
        .fillMaxHeight()
        .clip(RoundedCornerShape(4.dp))
        .background(Color(0xE6141824))
        .border(1.dp, Color(0x45FFFFFF), RoundedCornerShape(4.dp))
        .padding(if (compact) 10.dp else 14.dp)
        .verticalScroll(scrollState)
        .testTag("profile_tab_panel_${tab.name.lowercase()}"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        text = tab.label,
        fontFamily = TacticalCondensedFontFamily,
        fontWeight = FontWeight.Black,
        fontSize = if (compact) 13.sp else 15.sp,
        color = FFGoldBright,
        letterSpacing = 0.8.sp,
      )
      Box(
        modifier =
          Modifier.clip(RoundedCornerShape(3.dp))
            .background(Color(0xCC22283A))
            .border(0.8.dp, FFBorderGold, RoundedCornerShape(3.dp))
            .clickable(onClick = onToggleMode)
            .padding(horizontal = 8.dp, vertical = 3.dp),
      ) {
        Text(
          text = if (isBattleRoyaleMode) "⇄ BATTLE ROYALE" else "⇄ CLASH SQUAD",
          fontFamily = TacticalCondensedFontFamily,
          fontWeight = FontWeight.Bold,
          fontSize = if (compact) 9.sp else 10.sp,
          color = Color(0xFFF3F6FA),
        )
      }
    }

    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0x2EFFFFFF)))

    when (tab) {
      ProfileSidebarTab.OVERVIEW -> {
        val modeName = if (isBattleRoyaleMode) "BR-RANKED · S54" else "CS-RANKED · S28"
        Text(
          text = "$modeName CAREER OVERVIEW",
          fontFamily = TacticalCondensedFontFamily,
          fontWeight = FontWeight.Bold,
          fontSize = if (compact) 10.sp else 11.sp,
          color = Color(0xFFB7C0D1),
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          ProfileStatTile("GAMES", if (isBattleRoyaleMode) "642" else "318", Modifier.weight(1f), compact)
          ProfileStatTile("BOOYAHS", if (isBattleRoyaleMode) "184" else "162", Modifier.weight(1f), compact)
          ProfileStatTile("K/D RATIO", if (isBattleRoyaleMode) "4.28" else "3.94", Modifier.weight(1f), compact)
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          ProfileStatTile("HEADSHOT %", "46.8%", Modifier.weight(1f), compact)
          ProfileStatTile("LIKES", "$likesCount", Modifier.weight(1f), compact)
          ProfileStatTile("KO THIS RUN", "${hud.npcDefeatedCount}", Modifier.weight(1f), compact)
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          ProfileStatTile("GOLD COINS", "${hud.playerCash}", Modifier.weight(1f), compact)
          ProfileStatTile("AVG SURVIVAL", "14m 22s", Modifier.weight(1f), compact)
        }
      }

      ProfileSidebarTab.ROLE -> {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "COMBAT ROLE PROGRESSION",
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (compact) 10.sp else 11.sp,
            color = Color(0xFFB7C0D1),
          )
          Text(
            text = if (allowOthersToViewRole) "PUBLIC" else "PRIVATE",
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = if (compact) 8.5.sp else 9.5.sp,
            color = if (allowOthersToViewRole) Color(0xFF39D98A) else FFGoldBright,
            modifier =
              Modifier.clip(RoundedCornerShape(3.dp))
                .background(Color(0xCC0D111A))
                .border(
                  0.8.dp,
                  if (allowOthersToViewRole) Color(0x6639D98A) else FFBorderGold,
                  RoundedCornerShape(3.dp),
                )
                .padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
        ProfileRoleRow(
          roleName = "RUSHER · Lv. 2",
          desc = "Close-quarters assault specialist · SMG & Shotgun speed boost",
          progress = 0.82f,
          accent = Color(0xFFFF4F5A),
          badge = { ProfileRusherBadge2(modifier = Modifier.size(32.dp)) },
          compact = compact,
        )
        ProfileRoleRow(
          roleName = "SNIPER · Lv. 2",
          desc = "Long-range precision overwatch · High headshot accuracy",
          progress = 0.64f,
          accent = FFCyanDiamond,
          badge = { ProfileHeroicS54Shield(modifier = Modifier.size(32.dp)) },
          compact = compact,
        )
        ProfileRoleRow(
          roleName = "RIFLER · Lv. 3",
          desc = "Mid-range AR suppression & squad flank anchor",
          progress = 0.91f,
          accent = FFGoldBright,
          badge = { ProfileGoldenEmblem8(modifier = Modifier.size(32.dp)) },
          compact = compact,
        )
      }

      ProfileSidebarTab.HISTORY -> {
        val entries =
          listOf(
            Triple("#1 BOOYAH!", "BR-RANKED · ${hud.equippedWeapon.displayName}", "+42 PTS · 8 KILLS"),
            Triple("#2 TOP SQUAD", "BR-RANKED · NEXTERA", "+28 PTS · 6 KILLS"),
            Triple("#1 VICTORY", "CS-RANKED · 4-2", "+1 STAR · 9 KILLS"),
            Triple("#4 SURVIVAL", "BR-RANKED · INDIA ARENA", "+19 PTS · 5 KILLS"),
          )
        entries.forEach { (rank, sub, score) ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xCC0D111A))
                .border(0.8.dp, Color(0x28FFFFFF), RoundedCornerShape(4.dp))
                .padding(horizontal = 10.dp, vertical = 7.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = rank,
                fontFamily = TacticalCondensedFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = if (compact) 11.sp else 12.sp,
                color = if (rank.contains("#1")) FFGoldBright else Color(0xFFF2F5FA),
              )
              Text(
                text = sub,
                fontSize = if (compact) 8.5.sp else 9.5.sp,
                color = Color(0xFFA0A9BA),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Text(
              text = score,
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Bold,
              fontSize = if (compact) 9.5.sp else 10.5.sp,
              color = FFCyanDiamond,
            )
          }
        }
      }

      ProfileSidebarTab.WEAPON -> {
        val activeWeaponDef = ArmoryCatalog.weaponById(hud.armoryState.activeWeaponId)
        val activeSkinId = hud.armoryState.activeSkinByWeapon[activeWeaponDef.id] ?: activeWeaponDef.skins.first().id
        val activeSkinDef = ArmoryCatalog.skinById(activeSkinId)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(4.dp))
              .background(Color(0xCC0D111A))
              .border(1.dp, FFBorderGold, RoundedCornerShape(4.dp))
              .padding(10.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (hud.showGunOnProfile) "SHOWCASE: ${activeSkinDef.name}" else "PROFILE SHOWCASE HIDDEN",
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Black,
              fontSize = if (compact) 11.sp else 12.sp,
              color = Color(0xFFFF88B8),
            )
            Text(
              text = "${activeSkinDef.subtitle} · Active: ${hud.equippedWeapon.displayName}",
              fontSize = if (compact) 8.5.sp else 9.5.sp,
              color = Color(0xFFD0D7E5),
              maxLines = 2,
            )
          }
          if (hud.showGunOnProfile) {
            RealWeaponGlbImage(
              assetPath = activeSkinDef.modelAssetPath ?: activeWeaponDef.weaponType.modelAssetPath,
              contentDescription = activeSkinDef.name,
              showStudioGlow = true,
              glowColor = Color(activeSkinDef.auraHex),
              modifier = Modifier.width(116.dp).height(48.dp),
            )
          }
        }
        ProfileStatRow("OWNED SKINS", "${hud.armoryState.ownedSkinIds.size} UNLOCKED", compact)
        ProfileStatRow("GUNSMITH MODS", "${hud.armoryState.activeGunsmithMods.size} ACTIVE", compact)
        ProfileStatRow("OWNED WEAPONS", "${hud.ownedWeapons.size} UNLOCKED", compact)
        Spacer(modifier = Modifier.height(2.dp))
        Button(
          onClick = onOpenGunShop,
          colors = ButtonDefaults.buttonColors(containerColor = FFGoldBright, contentColor = Color(0xFF141414)),
          shape = RoundedCornerShape(4.dp),
          modifier = Modifier.fillMaxWidth().height(if (compact) 34.dp else 38.dp),
        ) {
          Text(
            text = "OPEN WEAPON ARMORY",
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = if (compact) 11.sp else 12.sp,
          )
        }
      }

      ProfileSidebarTab.ALBUM -> {
        Text(
          text = "PROFILE ALBUM & SHOWCASE SLOTS",
          fontFamily = TacticalCondensedFontFamily,
          fontWeight = FontWeight.Bold,
          fontSize = if (compact) 10.sp else 11.sp,
          color = Color(0xFFB7C0D1),
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Box(
            modifier =
              Modifier.weight(1f)
                .height(if (compact) 84.dp else 102.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xCC0D111A))
                .border(0.9.dp, Color(0x38FFFFFF), RoundedCornerShape(4.dp))
                .clickable { onShowToast("Heroic S54 Showcase Selected") }
                .padding(8.dp),
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
              modifier = Modifier.fillMaxSize(),
            ) {
              ProfileHeroicS54Shield(modifier = Modifier.size(34.dp))
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "S54 HEROIC",
                fontFamily = TacticalCondensedFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                color = Color(0xFFF3F6FA),
              )
            }
          }
          Box(
            modifier =
              Modifier.weight(1f)
                .height(if (compact) 84.dp else 102.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xCC0D111A))
                .border(0.9.dp, Color(0x38FFFFFF), RoundedCornerShape(4.dp))
                .clickable { onShowToast("Evo Scythe Lv.2 Equipped to Album") }
                .padding(8.dp),
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
              modifier = Modifier.fillMaxSize(),
            ) {
              ProfileEvoScytheArtwork(modifier = Modifier.width(80.dp).height(40.dp))
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "EVO SCYTHE · Lv.2",
                fontFamily = TacticalCondensedFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                color = FFGoldBright,
              )
            }
          }
        }
      }

      ProfileSidebarTab.HONOR_SCORE -> {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(4.dp))
              .background(Color(0xCC0D111A))
              .border(1.dp, Color(0xFF39D98A).copy(alpha = 0.65f), RoundedCornerShape(4.dp))
              .padding(12.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Shield,
            contentDescription = "Honor Score",
            tint = Color(0xFF39D98A),
            modifier = Modifier.size(34.dp),
          )
          Column {
            Text(
              text = "100 / 100",
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Black,
              fontSize = if (compact) 18.sp else 21.sp,
              color = Color(0xFF39D98A),
            )
            Text(
              text = "EXEMPLARY CONDUCT · ALL RANKED MODES UNLOCKED",
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Bold,
              fontSize = if (compact) 9.sp else 10.sp,
              color = Color(0xFFD6DCE8),
            )
          }
        }
        ProfileStatRow("CS-RANKED ACCESS", "UNLOCKED (MIN 95)", compact)
        ProfileStatRow("BR-RANKED ACCESS", "UNLOCKED (MIN 90)", compact)
        ProfileStatRow("WEEKLY HONOR BONUS", "+200 GOLD ACTIVE", compact)
      }

      ProfileSidebarTab.WISHLIST -> {
        Text(
          text = "SAVED BUNDLES & GUN WISHLIST",
          fontFamily = TacticalCondensedFontFamily,
          fontWeight = FontWeight.Bold,
          fontSize = if (compact) 10.sp else 11.sp,
          color = Color(0xFFB7C0D1),
        )
        val items =
          listOf(
            "SCAR - CUPID PINK (Lv. 4)" to "EQUIPPED",
            "EVO SCYTHE - VIOLET WING (Lv. 2)" to "OWNED",
            "CRIMSON HOODIE BUNDLE" to "WISHLIST",
          )
        items.forEach { (title, tag) ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xCC0D111A))
                .border(0.8.dp, Color(0x28FFFFFF), RoundedCornerShape(4.dp))
                .padding(horizontal = 10.dp, vertical = 7.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Filled.Star, contentDescription = null, tint = FFGoldBright, modifier = Modifier.size(14.dp))
              Text(
                text = title,
                fontFamily = TacticalCondensedFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 10.sp else 11.sp,
                color = Color(0xFFF3F6FA),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Text(
              text = tag,
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Bold,
              fontSize = 9.sp,
              color = if (tag == "WISHLIST") FFCyanDiamond else FFGoldBright,
            )
          }
        }
        Button(
          onClick = onOpenStyleShop,
          colors = ButtonDefaults.buttonColors(containerColor = FFGoldBright, contentColor = Color(0xFF141414)),
          shape = RoundedCornerShape(4.dp),
          modifier = Modifier.fillMaxWidth().height(if (compact) 34.dp else 38.dp),
        ) {
          Text(
            text = "OPEN VAULT & SKINS",
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = if (compact) 11.sp else 12.sp,
          )
        }
      }

      ProfileSidebarTab.GALLERY -> Unit
    }
  }
}

@Composable
private fun ProfileStatTile(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
  compact: Boolean,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier =
      modifier
        .clip(RoundedCornerShape(4.dp))
        .background(Color(0xCC0D111A))
        .border(0.8.dp, Color(0x28FFFFFF), RoundedCornerShape(4.dp))
        .padding(vertical = if (compact) 6.dp else 8.dp, horizontal = 6.dp),
  ) {
    Text(
      text = value,
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = FontWeight.Black,
      fontSize = if (compact) 13.sp else 15.sp,
      color = FFGoldBright,
      maxLines = 1,
    )
    Text(
      text = label,
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = FontWeight.Bold,
      fontSize = if (compact) 8.sp else 9.sp,
      color = Color(0xFFA8B1C2),
      maxLines = 1,
    )
  }
}

@Composable
private fun ProfileStatRow(
  label: String,
  value: String,
  compact: Boolean,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(4.dp))
        .background(Color(0xCC0D111A))
        .border(0.8.dp, Color(0x28FFFFFF), RoundedCornerShape(4.dp))
        .padding(horizontal = 10.dp, vertical = 7.dp),
  ) {
    Text(
      text = label,
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = FontWeight.Bold,
      fontSize = if (compact) 9.5.sp else 10.5.sp,
      color = Color(0xFFD0D7E5),
    )
    Text(
      text = value,
      fontFamily = TacticalCondensedFontFamily,
      fontWeight = FontWeight.ExtraBold,
      fontSize = if (compact) 9.5.sp else 10.5.sp,
      color = FFGoldBright,
    )
  }
}

@Composable
private fun ProfileRoleRow(
  roleName: String,
  desc: String,
  progress: Float,
  accent: Color,
  badge: @Composable () -> Unit,
  compact: Boolean,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(4.dp))
        .background(Color(0xCC0D111A))
        .border(0.8.dp, Color(0x28FFFFFF), RoundedCornerShape(4.dp))
        .padding(8.dp),
  ) {
    badge()
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text(
        text = roleName,
        fontFamily = TacticalCondensedFontFamily,
        fontWeight = FontWeight.Black,
        fontSize = if (compact) 11.sp else 12.sp,
        color = accent,
      )
      Text(
        text = desc,
        fontSize = if (compact) 8.5.sp else 9.5.sp,
        color = Color(0xFFB5BECE),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(5.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Color(0xFF23293A)),
      ) {
        Box(
          modifier =
            Modifier.fillMaxWidth(progress)
              .fillMaxHeight()
              .clip(RoundedCornerShape(3.dp))
              .background(accent),
        )
      }
    }
  }
}

@Composable
internal fun ProfileBioEditorDialog(
  initialBio: String,
  onSave: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var draft by remember(initialBio) { mutableStateOf(initialBio) }
  Dialog(onDismissRequest = onDismiss) {
    Column(
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier =
        Modifier.fillMaxWidth()
          .clip(RoundedCornerShape(6.dp))
          .background(Color(0xF5151926))
          .border(1.2.dp, FFBorderGold, RoundedCornerShape(6.dp))
          .padding(14.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(Icons.Filled.MilitaryTech, contentDescription = null, tint = FFGoldBright, modifier = Modifier.size(18.dp))
          Text(
            text = "EDIT SIGNATURE",
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = 14.sp,
            color = Color.White,
          )
        }
        Icon(
          imageVector = Icons.Filled.Close,
          contentDescription = "Close",
          tint = Color(0xFFD5DCE8),
          modifier = Modifier.size(20.dp).clickable(onClick = onDismiss),
        )
      }
      OutlinedTextField(
        value = draft,
        onValueChange = { if (it.length <= 90) draft = it },
        minLines = 3,
        maxLines = 4,
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedBorderColor = FFGoldBright,
            unfocusedBorderColor = Color(0x55FFFFFF),
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
          ),
        modifier = Modifier.fillMaxWidth().testTag("profile_bio_textfield"),
      )
      Row(
        horizontalArrangement = Arrangement.End,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Button(
          onClick = { onSave(draft.ifBlank { "live Tournament\nMy channel name\nNS RAFTAR 2" }) },
          colors = ButtonDefaults.buttonColors(containerColor = FFGoldBright, contentColor = Color(0xFF141414)),
          shape = RoundedCornerShape(4.dp),
        ) {
          Text(
            text = "SAVE SIGNATURE",
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = 12.sp,
          )
        }
      }
    }
  }
}

@Composable
internal fun ProfileQrCodeDialog(
  playerName: String,
  uidText: String,
  onCopyUid: () -> Unit,
  onDismiss: () -> Unit,
) {
  Dialog(onDismissRequest = onDismiss) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier =
        Modifier.fillMaxWidth()
          .clip(RoundedCornerShape(6.dp))
          .background(Color(0xF5151926))
          .border(1.2.dp, FFBorderGold, RoundedCornerShape(6.dp))
          .padding(16.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "PLAYER QR CODE",
          fontFamily = TacticalCondensedFontFamily,
          fontWeight = FontWeight.Black,
          fontSize = 14.sp,
          color = FFGoldBright,
        )
        Icon(
          imageVector = Icons.Filled.Close,
          contentDescription = "Close",
          tint = Color(0xFFD5DCE8),
          modifier = Modifier.size(20.dp).clickable(onClick = onDismiss),
        )
      }
      Box(
        modifier =
          Modifier.size(132.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White)
            .padding(10.dp),
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val cells = 11
          val cell = size.width / cells
          val hash = uidText.hashCode()
          for (r in 0 until cells) {
            for (c in 0 until cells) {
              val isCorner =
                (r < 3 && c < 3) || (r < 3 && c >= cells - 3) || (r >= cells - 3 && c < 3)
              val bit = ((hash ushr ((r * 7 + c * 13) and 31)) and 1) == 1
              if (isCorner || bit) {
                drawRect(
                  color = Color(0xFF10131C),
                  topLeft = Offset(c * cell, r * cell),
                  size = Size(cell * 0.92f, cell * 0.92f),
                )
              }
            }
          }
        }
      }
      Text(
        text = "$playerName · UID: $uidText",
        fontFamily = TacticalCondensedFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        color = Color.White,
      )
      Button(
        onClick = {
          onCopyUid()
          onDismiss()
        },
        colors = ButtonDefaults.buttonColors(containerColor = FFGoldBright, contentColor = Color(0xFF141414)),
        shape = RoundedCornerShape(4.dp),
      ) {
        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "COPY UID",
          fontFamily = TacticalCondensedFontFamily,
          fontWeight = FontWeight.Black,
          fontSize = 12.sp,
        )
      }
    }
  }
}
