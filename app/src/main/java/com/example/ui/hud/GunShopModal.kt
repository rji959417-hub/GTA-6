package com.example.ui.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SportsMma
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.state.ArmoryCatalog
import com.example.game.state.HudSnapshot
import com.example.game.state.WeaponType
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GoldenHour
import com.example.ui.theme.NeonPink
import com.example.ui.theme.PalmMint
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViceSurfaceSolid
import com.example.ui.theme.ViceVoid

@Composable
fun GunShopModal(
  hud: HudSnapshot,
  onBuyOrEquip: (WeaponType) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val firearms = remember { WeaponType.entries.filter { it.isFirearm } }

  BoxWithConstraints(
    modifier =
      modifier
        .fillMaxSize()
        .background(ViceVoid.copy(alpha = 0.80f))
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 12.dp, vertical = 10.dp),
    contentAlignment = Alignment.Center,
  ) {
    val compactMobile = maxHeight <= 500.dp || maxWidth <= 950.dp
    val cardWidth = if (compactMobile) 138.dp else 156.dp
    val cardArtHeight = if (compactMobile) 64.dp else 78.dp

    Column(
      modifier =
        Modifier.fillMaxWidth()
          .widthIn(max = 980.dp)
          .clip(RoundedCornerShape(if (compactMobile) 16.dp else 22.dp))
          .background(
            Brush.verticalGradient(
              listOf(ViceSurfaceSolid, Color(0xFF0A0F1D)),
            ),
          )
          .border(
            1.2.dp,
            ElectricCyan.copy(alpha = 0.65f),
            RoundedCornerShape(if (compactMobile) 16.dp else 22.dp),
          )
          .padding(horizontal = if (compactMobile) 12.dp else 18.dp, vertical = if (compactMobile) 10.dp else 16.dp),
      verticalArrangement = Arrangement.spacedBy(if (compactMobile) 8.dp else 12.dp),
    ) {
      // Header bar with title, melee FISTS toggle chip, and close button
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f).padding(end = 8.dp),
        ) {
          Icon(
            Icons.Filled.Storefront,
            contentDescription = "Guns Arsenal",
            tint = ElectricCyan,
            modifier = Modifier.size(if (compactMobile) 22.dp else 26.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Column {
            Text(
              text = "GUNS ARSENAL · ${firearms.size}",
              style = if (compactMobile) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineMedium,
              color = TextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "Swipe line to equip any 3D gun",
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary,
              maxLines = 1,
            )
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val fistsEquipped = hud.equippedWeapon == WeaponType.FISTS
          Surface(
            onClick = { onBuyOrEquip(WeaponType.FISTS) },
            shape = RoundedCornerShape(10.dp),
            color = if (fistsEquipped) ElectricCyan.copy(alpha = 0.22f) else ViceVoid.copy(alpha = 0.72f),
            modifier =
              Modifier.heightIn(min = 48.dp)
                .border(
                  1.dp,
                  if (fistsEquipped) ElectricCyan else TextSecondary.copy(alpha = 0.45f),
                  RoundedCornerShape(10.dp),
                )
                .testTag("weapon_action_FISTS")
                .semantics { contentDescription = "Equip Fists melee" },
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
              Icon(
                Icons.Filled.SportsMma,
                contentDescription = null,
                tint = if (fistsEquipped) ElectricCyan else TextPrimary,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = if (fistsEquipped) "FISTS ✓" else "FISTS",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (fistsEquipped) ElectricCyan else TextPrimary,
                maxLines = 1,
              )
            }
          }

          IconButton(
            onClick = onClose,
            modifier = Modifier.size(48.dp).testTag("close_gun_shop_button"),
          ) {
            Icon(Icons.Filled.Close, contentDescription = "Close Guns Menu", tint = TextPrimary)
          }
        }
      }

      // Single horizontal scrollable row displaying ALL 11 new GLB guns with name & icon
      LazyRow(
        modifier = Modifier.fillMaxWidth().testTag("guns_single_row_list"),
        horizontalArrangement = Arrangement.spacedBy(if (compactMobile) 8.dp else 10.dp),
        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
      ) {
        items(firearms, key = { it.name }) { weapon ->
          val owned = weapon in hud.ownedWeapons || weapon.price == 0
          val equipped = hud.equippedWeapon == weapon
          val canAfford = hud.playerCash >= weapon.price
          val armoryDef = remember(weapon) { ArmoryCatalog.defaultWeaponForType(weapon) }
          val skinDef = remember(armoryDef) { armoryDef.skins.first() }
          val accentColor =
            when {
              equipped -> ElectricCyan
              weapon.isHeavyMg -> GoldenHour
              weapon.isRifle -> ElectricCyan
              weapon.isSmg -> NeonPink
              else -> PalmMint
            }

          Column(
            modifier =
              Modifier.width(cardWidth)
                .clip(RoundedCornerShape(14.dp))
                .background(
                  Brush.verticalGradient(
                    if (equipped) {
                      listOf(Color(0xFF102A42), Color(0xFF0A1424))
                    } else {
                      listOf(Color(0xFF131A2C), Color(0xFF0B101D))
                    },
                  ),
                )
                .border(
                  width = if (equipped) 1.8.dp else 1.dp,
                  color = if (equipped) ElectricCyan else accentColor.copy(alpha = 0.42f),
                  shape = RoundedCornerShape(14.dp),
                )
                .clickable(enabled = owned || canAfford) { onBuyOrEquip(weapon) }
                .padding(horizontal = 8.dp, vertical = if (compactMobile) 8.dp else 10.dp)
                .testTag("gun_card_${weapon.name}"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compactMobile) 5.dp else 7.dp),
          ) {
            // Category pill
            Text(
              text = weapon.categoryLabel,
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
              color = accentColor,
              maxLines = 1,
              modifier =
                Modifier.clip(RoundedCornerShape(6.dp))
                  .background(accentColor.copy(alpha = 0.14f))
                  .padding(horizontal = 7.dp, vertical = 2.dp),
            )

            // Gun vector art box
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .height(cardArtHeight)
                  .clip(RoundedCornerShape(10.dp))
                  .background(ViceVoid.copy(alpha = 0.65f))
                  .border(0.8.dp, accentColor.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
                  .padding(horizontal = 6.dp, vertical = 4.dp),
              contentAlignment = Alignment.Center,
            ) {
              Canvas(modifier = Modifier.fillMaxSize()) {
                drawGunCardSilhouette(weapon = weapon, primary = Color(skinDef.primaryHex), accent = accentColor)
              }
            }

            // Full gun name
            Text(
              text = weapon.displayName,
              style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (compactMobile) 12.sp else 13.sp,
              ),
              color = TextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth(),
            )

            // Stats row
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "DMG ${weapon.damage.toInt()}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = GoldenHour,
                maxLines = 1,
              )
              Text(
                text = "MAG ${weapon.magazineSize}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = TextSecondary,
                maxLines = 1,
              )
            }

            // Accessible 48dp Equip / Buy button
            Button(
              onClick = { onBuyOrEquip(weapon) },
              enabled = owned || canAfford,
              colors =
                ButtonDefaults.buttonColors(
                  containerColor =
                    when {
                      equipped -> ElectricCyan
                      owned -> PalmMint
                      canAfford -> NeonPink
                      else -> Color(0xFF393948)
                    },
                  contentColor = ViceVoid,
                ),
              shape = RoundedCornerShape(10.dp),
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .testTag("weapon_action_${weapon.name}"),
            ) {
              if (equipped) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("EQUIPPED", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelSmall, maxLines = 1)
              } else if (owned) {
                Text("EQUIP", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelSmall, maxLines = 1)
              } else {
                Text("BUY $${weapon.price}", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelSmall, maxLines = 1)
              }
            }
          }
        }
      }
    }
  }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGunCardSilhouette(
  weapon: WeaponType,
  primary: Color,
  accent: Color,
) {
  val tint = Color.White.copy(alpha = 0.94f)
  // Soft glow backing behind weapon silhouette
  drawCircle(
    brush =
      Brush.radialGradient(
        colors = listOf(accent.copy(alpha = 0.24f), Color.Transparent),
        center = androidx.compose.ui.geometry.Offset(size.width * 0.5f, size.height * 0.5f),
        radius = size.minDimension * 0.72f,
      ),
    radius = size.minDimension * 0.72f,
  )
  // Subtle primary tint bar under receiver
  drawRoundRect(
    color = primary.copy(alpha = 0.35f),
    topLeft = androidx.compose.ui.geometry.Offset(size.width * 0.14f, size.height * 0.68f),
    size = androidx.compose.ui.geometry.Size(size.width * 0.72f, size.height * 0.06f),
    cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f),
  )
  drawWhiteWeaponSilhouette(weapon = weapon, tint = tint)
}
