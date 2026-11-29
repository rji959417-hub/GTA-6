package com.example.ui.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EventSeat
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material.icons.filled.SportsMma
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.state.HudSnapshot
import com.example.game.state.TimeOfDayPreset
import com.example.game.state.WeatherMode
import com.example.game.world.HouseSpec
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GoldenHour
import com.example.ui.theme.NeonPink
import com.example.ui.theme.PalmMint
import com.example.ui.theme.SunsetCoral
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViceSurface
import com.example.ui.theme.ViceSurfaceSolid
import com.example.ui.theme.ViceVoid

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TitleScreenOverlay(
  onPlayClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(
    modifier =
      modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors =
              listOf(
                ViceVoid.copy(alpha = 0.42f),
                ViceVoid.copy(alpha = 0.22f),
                ViceVoid.copy(alpha = 0.86f),
              )
          )
        )
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 24.dp, vertical = 14.dp),
    contentAlignment = Alignment.BottomCenter,
  ) {
    val isWideLandscape = maxWidth >= 560.dp && maxHeight < 500.dp

    if (isWideLandscape) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        modifier =
          Modifier.widthIn(max = 780.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(ViceSurface.copy(alpha = 0.84f))
            .border(
              1.5.dp,
              Brush.linearGradient(listOf(NeonPink, GoldenHour, ElectricCyan)),
              RoundedCornerShape(24.dp),
            )
            .padding(horizontal = 24.dp, vertical = 18.dp),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.tagline_subtitle),
            style = MaterialTheme.typography.labelSmall,
            color = ElectricCyan,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = "VICE HORIZON",
            style = MaterialTheme.typography.displayMedium,
            color = TextPrimary,
          )
          Spacer(modifier = Modifier.height(8.dp))
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            FeatureChip(Icons.Filled.FlightTakeoff, "Plane & Chute Drop", ElectricCyan)
            FeatureChip(Icons.Filled.Home, "Nextera · 12 POIs", PalmMint)
            FeatureChip(Icons.Filled.SportsMma, "BR Combat Bots", NeonPink)
            FeatureChip(Icons.Filled.Storefront, "Gun Shop", GoldenHour)
          }
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = stringResource(R.string.label_controls_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
        }

        Button(
          onClick = onPlayClick,
          colors =
            ButtonDefaults.buttonColors(containerColor = NeonPink, contentColor = ViceVoid),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.width(190.dp).height(56.dp).testTag("play_button"),
        ) {
          Icon(Icons.Filled.PlayArrow, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.action_play),
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
    } else {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
          Modifier.widthIn(max = 540.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(ViceSurface.copy(alpha = 0.84f))
            .border(
              1.5.dp,
              Brush.linearGradient(listOf(NeonPink, GoldenHour, ElectricCyan)),
              RoundedCornerShape(28.dp),
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 22.dp),
      ) {
        Text(
          text = stringResource(R.string.tagline_subtitle),
          style = MaterialTheme.typography.labelSmall,
          color = ElectricCyan,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "VICE HORIZON",
          style = MaterialTheme.typography.displayLarge,
          color = TextPrimary,
        )
        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FeatureChip(Icons.Filled.FlightTakeoff, "Plane & Chute Drop", ElectricCyan)
          FeatureChip(Icons.Filled.Home, "Nextera · 12 POIs", PalmMint)
          FeatureChip(Icons.Filled.SportsMma, "BR Combat Bots", NeonPink)
          FeatureChip(Icons.Filled.Storefront, "Gun Shop", GoldenHour)
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(
          text = stringResource(R.string.label_controls_hint),
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(18.dp))

        Button(
          onClick = onPlayClick,
          colors =
            ButtonDefaults.buttonColors(containerColor = NeonPink, contentColor = ViceVoid),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth().height(54.dp).testTag("play_button"),
        ) {
          Icon(Icons.Filled.PlayArrow, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.action_play),
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
    }
  }
}

@Composable
private fun FeatureChip(icon: ImageVector, label: String, color: Color) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.clip(RoundedCornerShape(50))
        .background(color.copy(alpha = 0.14f))
        .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(50))
        .padding(horizontal = 10.dp, vertical = 5.dp),
  ) {
    Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
    Spacer(modifier = Modifier.width(5.dp))
    Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PauseMapModal(
  hud: HudSnapshot,
  houses: List<HouseSpec>,
  onResume: () -> Unit,
  onTeleportHouse: (Int) -> Unit,
  onTeleportGunShop: () -> Unit,
  onTeleportPier: () -> Unit,
  onSummonCar: () -> Unit,
  onResetWorld: () -> Unit,
  onSelectTime: (TimeOfDayPreset) -> Unit,
  onSelectWeather: (WeatherMode) -> Unit = {},
  onToggleAutoWeather: () -> Unit = {},
  onTeleportMarket: () -> Unit = {},
  onTeleportWaterfall: () -> Unit = {},
  onTeleportAtoll: () -> Unit = {},
  onTeleportPoliceStation: () -> Unit = {},
  onCycleCamera: () -> Unit,
  onAirplaneDrop: () -> Unit,
  onReturnToLobby: () -> Unit = {},
  onToggleSkillKelly: () -> Unit = {},
  onToggleSkillAlok: () -> Unit = {},
  onToggleSkillJoseph: () -> Unit = {},
  onShrinkSafeZone: () -> Unit = {},
  onResetRunProgress: () -> Unit = {},
  onTapTacticalMapAutoSprint: (Float, Float) -> Unit = { _, _ -> },
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(
    modifier =
      modifier
        .fillMaxSize()
        .background(ViceVoid.copy(alpha = 0.72f))
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(10.dp),
    contentAlignment = Alignment.Center,
  ) {
    val compactMobile = maxHeight <= 500.dp || maxWidth <= 950.dp
    val wideModal = maxWidth >= 560.dp
    val cardPaddingV = if (compactMobile) 6.dp else 10.dp
    val cardPaddingH = if (compactMobile) 10.dp else 14.dp
    val btnHeight = if (compactMobile) 34.dp else 44.dp
    val btnPad = if (compactMobile) PaddingValues(horizontal = 8.dp, vertical = 4.dp) else ButtonDefaults.ContentPadding

    Column(
      modifier =
        Modifier.widthIn(max = if (wideModal) (if (compactMobile) 600.dp else 680.dp) else 460.dp)
          .clip(RoundedCornerShape(if (compactMobile) 16.dp else 24.dp))
          .background(ViceSurfaceSolid)
          .border(1.3.dp, ElectricCyan.copy(alpha = 0.5f), RoundedCornerShape(if (compactMobile) 16.dp else 24.dp))
          .verticalScroll(rememberScrollState())
          .padding(if (compactMobile) 12.dp else 18.dp),
      verticalArrangement = Arrangement.spacedBy(if (compactMobile) 8.dp else 12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val isIndiaMap = hud.activeMapId == com.example.game.state.GameMapId.INDIA
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
          Text(
            text = if (isIndiaMap) "INDIA 3D LANDMARK MAP" else "NEXTERA WORLD MAP",
            style = if (compactMobile) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineMedium,
            color = TextPrimary,
          )
          Text(
            text =
              if (isIndiaMap) "Kashmir · Jaisalmer · Taj Mahal · India Gate · Unity · Gateway · Konark · Kaziranga · Meenakshi · Cape"
              else "Intellect Center · Farmtopia · Turbine Red Bridge · Grav Labs · Deca Square · Rust Town",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = if (compactMobile) 9.5.sp else 12.sp),
            color = TextSecondary,
          )
        }
        Button(
          onClick = onResume,
          colors = ButtonDefaults.buttonColors(containerColor = NeonPink, contentColor = ViceVoid),
          shape = RoundedCornerShape(if (compactMobile) 9.dp else 12.dp),
          contentPadding = btnPad,
          modifier = Modifier.height(btnHeight).testTag("resume_button"),
        ) {
          Text(
            text = stringResource(R.string.action_resume),
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compactMobile) 10.sp else 12.sp),
          )
        }
      }

      // Free Fire BR Live Telemetry Strip + 8x8 Interactive Map + Speed Skills
      TacticalBrPanel(
        hud = hud,
        houses = houses,
        compactMobile = compactMobile,
        onToggleSkillKelly = onToggleSkillKelly,
        onToggleSkillAlok = onToggleSkillAlok,
        onToggleSkillJoseph = onToggleSkillJoseph,
        onShrinkSafeZone = onShrinkSafeZone,
        onResetRunProgress = onResetRunProgress,
        onTapTacticalMapAutoSprint = onTapTacticalMapAutoSprint,
      )

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Vice Arms Gun Shop Fast Travel Card
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(ViceVoid.copy(alpha = 0.65f))
              .border(1.dp, SunsetCoral.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
              .clickable(onClick = onTeleportGunShop)
              .padding(horizontal = 14.dp, vertical = 10.dp)
              .testTag("teleport_gun_shop"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              Icons.Filled.Storefront,
              contentDescription = "Vice Arms Gun Shop",
              tint = SunsetCoral,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text("Vice Arms Gun Shop", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
              Text("Pistols, SMGs, Shotguns & Rifles · Cash $${hud.playerCash}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
          }
          Text("SHOP", style = MaterialTheme.typography.labelLarge, color = SunsetCoral)
        }

        // Vice PD Police Station HQ Fast Travel Card
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(ViceVoid.copy(alpha = 0.65f))
              .border(1.dp, ElectricCyan.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
              .clickable(onClick = onTeleportPoliceStation)
              .padding(horizontal = 14.dp, vertical = 10.dp)
              .testTag("teleport_police_station"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              Icons.Filled.Security,
              contentDescription = "Vice PD Police Station",
              tint = ElectricCyan,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text("Vice PD Police Station HQ", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
              Text("2-Story Precinct, Helipad Roof & Patrol Cruisers", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
          }
          Text("POLICE HQ", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
        }

        houses.forEachIndexed { index, house ->
          val accent = if (house.floors >= 2) PalmMint else GoldenHour
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(ViceVoid.copy(alpha = 0.6f))
                .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
                .clickable { onTeleportHouse(index) }
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("teleport_house_$index"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                Icons.Filled.Home,
                contentDescription = house.name,
                tint = accent,
                modifier = Modifier.size(22.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Column {
                Text(house.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(house.subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
              }
            }
            Text(
              text =
                when {
                  house.hasRooftop -> "ROOF · 2F"
                  house.floors >= 2 -> "2F · GO"
                  else -> "GO"
                },
              style = MaterialTheme.typography.labelLarge,
              color = if (house.floors >= 2) PalmMint else ElectricCyan,
            )
          }
        }

        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(ViceVoid.copy(alpha = 0.6f))
              .border(1.dp, PalmMint.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
              .clickable(onClick = onTeleportPier)
              .padding(horizontal = 14.dp, vertical = 10.dp)
              .testTag("teleport_boat_pier"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              Icons.Filled.DirectionsBoat,
              contentDescription = "Marina Boat Pier",
              tint = PalmMint,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              val isIndia = hud.activeMapId == com.example.game.state.GameMapId.INDIA
              Text(if (isIndia) "Mumbai Gateway Pier" else "Grav Labs Marina Pier", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
              Text(if (isIndia) "Gateway Harbor Boats · Arabian Sea & Lakshadweep" else "2 Docked Speedboats · SW Bay Sailing", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
          }
          Text("SAIL", style = MaterialTheme.typography.labelLarge, color = PalmMint)
        }

        // POI Fast Travel Cards
        val isIndiaPoi = hud.activeMapId == com.example.game.state.GameMapId.INDIA
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(ViceVoid.copy(alpha = 0.6f))
              .border(1.dp, PalmMint.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
              .clickable(onClick = onTeleportMarket)
              .padding(horizontal = 14.dp, vertical = 10.dp)
              .testTag("teleport_market"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.ShoppingBasket, contentDescription = "Produce Market", tint = PalmMint, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(if (isIndiaPoi) "Bharat Spice Bazaar" else "Farmtopia Produce Market", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
              Text(if (isIndiaPoi) "Sabzi Mandi, Masala & Handloom Stalls" else "Central Harvest Stalls, Fresh Veg & Custom Gear", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
          }
          Text(if (isIndiaPoi) "BAZAAR" else "FARMTOPIA", style = MaterialTheme.typography.labelLarge, color = PalmMint)
        }

        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(ViceVoid.copy(alpha = 0.6f))
              .border(1.dp, ElectricCyan.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
              .clickable(onClick = onTeleportWaterfall)
              .padding(horizontal = 14.dp, vertical = 10.dp)
              .testTag("teleport_waterfall"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Landscape, contentDescription = "Landmark Falls", tint = ElectricCyan, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(if (isIndiaPoi) "Kashmir Himalayas & Falls" else "Intellect Moat & Falls", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
              Text(if (isIndiaPoi) "Snow Peaks, Temple Shrine & Valley Cascade" else "North Island Bridges, Citadel & Cascade Jharna", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
          }
          Text(if (isIndiaPoi) "KASHMIR" else "INTELLECT", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
        }

        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(ViceVoid.copy(alpha = 0.6f))
              .border(1.dp, GoldenHour.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
              .clickable(onClick = onTeleportAtoll)
              .padding(horizontal = 14.dp, vertical = 10.dp)
              .testTag("teleport_atoll"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.DirectionsBoat, contentDescription = "Island Fast Travel", tint = GoldenHour, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(if (isIndiaPoi) "Lakshadweep Coral Islands" else "Turbine Bluff & Red Bridge", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
              Text(if (isIndiaPoi) "Tropical Palms, Island Cottages & Arabian Lagoon" else "West Headland Windmills, Cove & Suspension Bridge", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
          }
          Text(if (isIndiaPoi) "ISLANDS" else "TURBINE", style = MaterialTheme.typography.labelLarge, color = GoldenHour)
        }
      }

      Text("ATMOSPHERE", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TimeOfDayPreset.entries.forEach { preset ->
          val active = hud.timePreset == preset
          Box(
            modifier =
              Modifier.clip(RoundedCornerShape(12.dp))
                .background(if (active) SunsetCoral.copy(alpha = 0.25f) else ViceVoid)
                .border(
                  1.dp,
                  if (active) SunsetCoral else Color.White.copy(alpha = 0.2f),
                  RoundedCornerShape(12.dp),
                )
                .clickable { onSelectTime(preset) }
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("time_preset_${preset.name}")
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                Icons.Filled.WbTwilight,
                contentDescription = null,
                tint = if (active) GoldenHour else TextSecondary,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(preset.label, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
            }
          }
        }
      }

      Text("LIVE WEATHER", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        WeatherMode.entries.forEach { mode ->
          val active = hud.weatherMode == mode
          Box(
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(12.dp))
                .background(if (active) ElectricCyan.copy(alpha = 0.25f) else ViceVoid)
                .border(
                  1.dp,
                  if (active) ElectricCyan else Color.White.copy(alpha = 0.2f),
                  RoundedCornerShape(12.dp),
                )
                .clickable { onSelectWeather(mode) }
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("weather_mode_${mode.name}")
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                Icons.Filled.Thunderstorm,
                contentDescription = mode.label,
                tint = if (active) ElectricCyan else TextSecondary,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(mode.label, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
            }
          }
        }
        Box(
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(12.dp))
              .background(if (hud.autoWeatherCycle) PalmMint.copy(alpha = 0.24f) else ViceVoid)
              .border(
                1.dp,
                if (hud.autoWeatherCycle) PalmMint else Color.White.copy(alpha = 0.2f),
                RoundedCornerShape(12.dp),
              )
              .clickable(onClick = onToggleAutoWeather)
              .padding(horizontal = 12.dp, vertical = 8.dp)
              .testTag("auto_weather_button")
        ) {
          Text(
            text = if (hud.autoWeatherCycle) "AUTO WEATHER: ON" else "AUTO WEATHER: OFF",
            style = MaterialTheme.typography.labelSmall,
            color = if (hud.autoWeatherCycle) PalmMint else TextSecondary,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (compactMobile) 6.dp else 8.dp),
      ) {
        OutlinedButton(
          onClick = onSummonCar,
          shape = RoundedCornerShape(if (compactMobile) 9.dp else 12.dp),
          contentPadding = btnPad,
          modifier = Modifier.weight(1f).height(btnHeight).testTag("summon_car_button"),
        ) {
          Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(if (compactMobile) 14.dp else 18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("CAR", color = TextPrimary, style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compactMobile) 9.5.sp else 11.sp))
        }
        OutlinedButton(
          onClick = onAirplaneDrop,
          shape = RoundedCornerShape(if (compactMobile) 9.dp else 12.dp),
          contentPadding = btnPad,
          modifier = Modifier.weight(1f).height(btnHeight).testTag("plane_redrop_button"),
        ) {
          Icon(Icons.Filled.FlightTakeoff, contentDescription = null, tint = NeonPink, modifier = Modifier.size(if (compactMobile) 14.dp else 18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("PLANE DROP", color = TextPrimary, style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compactMobile) 9.5.sp else 11.sp))
        }
        OutlinedButton(
          onClick = onCycleCamera,
          shape = RoundedCornerShape(if (compactMobile) 9.dp else 12.dp),
          contentPadding = btnPad,
          modifier = Modifier.weight(1f).height(btnHeight).testTag("cycle_camera_modal_button"),
        ) {
          Icon(Icons.Filled.Videocam, contentDescription = null, tint = GoldenHour, modifier = Modifier.size(if (compactMobile) 14.dp else 18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text(hud.cameraMode.label, color = TextPrimary, style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compactMobile) 9.5.sp else 11.sp))
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (compactMobile) 6.dp else 8.dp),
      ) {
        OutlinedButton(
          onClick = onResetWorld,
          shape = RoundedCornerShape(if (compactMobile) 9.dp else 12.dp),
          contentPadding = btnPad,
          modifier = Modifier.weight(1f).height(btnHeight).testTag("reset_world_button"),
        ) {
          Icon(Icons.Filled.Refresh, contentDescription = null, tint = NeonPink, modifier = Modifier.size(if (compactMobile) 14.dp else 18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text(stringResource(R.string.action_reset_pos), color = TextPrimary, style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compactMobile) 9.5.sp else 11.sp))
        }
        OutlinedButton(
          onClick = onReturnToLobby,
          shape = RoundedCornerShape(if (compactMobile) 9.dp else 12.dp),
          contentPadding = btnPad,
          modifier = Modifier.weight(1f).height(btnHeight).testTag("return_to_lobby_button"),
        ) {
          Icon(Icons.Filled.Home, contentDescription = null, tint = GoldenHour, modifier = Modifier.size(if (compactMobile) 14.dp else 18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("BACK TO LOBBY", color = GoldenHour, style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compactMobile) 9.5.sp else 11.sp))
        }
      }
    }
  }
}

@Composable
private fun TacticalBrPanel(
  hud: HudSnapshot,
  houses: List<HouseSpec>,
  compactMobile: Boolean,
  onToggleSkillKelly: () -> Unit,
  onToggleSkillAlok: () -> Unit,
  onToggleSkillJoseph: () -> Unit,
  onShrinkSafeZone: () -> Unit,
  onResetRunProgress: () -> Unit,
  onTapTacticalMapAutoSprint: (Float, Float) -> Unit,
) {
  val textMeasurer = rememberTextMeasurer()
  val isIndiaMap = hud.activeMapId == com.example.game.state.GameMapId.INDIA

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(ViceVoid.copy(alpha = 0.72f))
        .border(1.dp, ElectricCyan.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
        .padding(if (compactMobile) 10.dp else 12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // 4-Stat Live Grid
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      val speedText = String.format(java.util.Locale.US, "%.2f m/s", hud.maxSprintSpeedMps)
      TacticalStatTile("SPRINT SPEED", speedText, GoldenHour, Modifier.weight(1f))
      TacticalStatTile("DISTANCE", "${hud.distanceRunMeters} m", ElectricCyan, Modifier.weight(1f))
      TacticalStatTile("GRID", hud.gridCoordLabel.substringBefore(" ·"), PalmMint, Modifier.weight(0.75f))
      TacticalStatTile("SCALE", "1.92 km", SunsetCoral, Modifier.weight(0.85f))
    }

    // Interactive 8x8 Tactical Map Canvas (Tap to Auto-Sprint in 3D!)
    val mapSize = if (compactMobile) 210.dp else 248.dp
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.Top,
    ) {
      Box(
        modifier =
          Modifier.size(mapSize)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0A243D))
            .border(1.2.dp, ElectricCyan.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            .pointerInput(Unit) {
              detectTapGestures { offset ->
                val wx = ((offset.x / size.width.toFloat()) * 480f - 240f).coerceIn(-234f, 234f)
                val wz = ((offset.y / size.height.toFloat()) * 480f - 240f).coerceIn(-234f, 234f)
                onTapTacticalMapAutoSprint(wx, wz)
              }
            }
            .testTag("tactical_8x8_map_canvas")
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val w = size.width
          val h = size.height
          fun toPx(wx: Float, wz: Float): Offset =
            Offset(((wx + 240f) / 480f) * w, ((wz + 240f) / 480f) * h)

          drawRect(color = Color(0xFF0A243D))

          // 8x8 Tactical Grid A..H / 1..8
          val stepX = w / 8f
          val stepY = h / 8f
          for (i in 0..8) {
            drawLine(Color.White.copy(alpha = 0.12f), Offset(i * stepX, 0f), Offset(i * stepX, h), strokeWidth = 1f)
            drawLine(Color.White.copy(alpha = 0.12f), Offset(0f, i * stepY), Offset(w, i * stepY), strokeWidth = 1f)
          }
          val gridLabelStyle = TextStyle(color = Color.White.copy(alpha = 0.35f), fontSize = 8.sp, fontWeight = FontWeight.Bold)
          for (c in 0..7) {
            val colChar = ('A'.code + c).toChar().toString()
            drawText(textMeasurer, colChar, topLeft = Offset(c * stepX + 3f, 2f), style = gridLabelStyle)
          }
          for (r in 0..7) {
            drawText(textMeasurer, "${r + 1}", topLeft = Offset(3f, r * stepY + 10f), style = gridLabelStyle)
          }

          if (isIndiaMap) {
            val indiaPoly =
              Path().apply {
                val p0 = toPx(-52f, -218f)
                moveTo(p0.x, p0.y)
                listOf(
                  Pair(-22f, -186f), Pair(-10f, -142f), Pair(60f, -100f), Pair(84f, -72f),
                  Pair(122f, -76f), Pair(178f, -118f), Pair(216f, -96f), Pair(192f, -36f),
                  Pair(148f, -48f), Pair(96f, -46f), Pair(76f, -6f), Pair(36f, 44f),
                  Pair(-12f, 122f), Pair(-54f, 218f), Pair(-94f, 148f), Pair(-124f, 38f),
                  Pair(-178f, -16f), Pair(-182f, -54f), Pair(-148f, -64f), Pair(-142f, -124f),
                  Pair(-96f, -172f),
                ).forEach { (lx, lz) ->
                  val pt = toPx(lx, lz)
                  lineTo(pt.x, pt.y)
                }
                close()
              }
            drawPath(indiaPoly, color = Color(0xFF284D35))
            drawCircle(Color(0xFF447849), radius = 15f * w / 480f, center = toPx(-172f, 124f))
            drawCircle(Color(0xFF447849), radius = 12f * w / 480f, center = toPx(166f, 134f))
            drawCircle(Color(0xFF447849), radius = 11f * w / 480f, center = toPx(168f, 162f))
            // Andaman Sentosa Bridge & Siliguri Bridge
            drawLine(GoldenHour.copy(alpha = 0.85f), toPx(28f, 118f), toPx(158f, 134f), strokeWidth = 2.4f)
            drawLine(Color(0xFFD1D5DB), toPx(76f, -62f), toPx(122f, -62f), strokeWidth = 2.6f)
          } else {
            // Nextera major lobes
            val lobes = listOf(
              Triple(-18f, -184f, 70f), Triple(-218f, 6f, 36f), Triple(-172f, -86f, 56f),
              Triple(-24f, 22f, 112f), Triple(-158f, 166f, 60f), Triple(-6f, 168f, 80f),
              Triple(146f, 134f, 64f), Triple(164f, -14f, 74f), Triple(126f, -146f, 54f),
            )
            for ((lx, lz, lr) in lobes) {
              drawCircle(Color(0xFF284D35), radius = lr * w / 480f, center = toPx(lx, lz))
            }
          }

          // Houses
          for (house in houses) {
            val tl = toPx(house.centerX - house.width * 0.5f, house.centerZ - house.depth * 0.5f)
            val sz = Size(house.width * w / 480f, house.depth * h / 480f)
            drawRect(GoldenHour.copy(alpha = 0.78f), topLeft = tl, size = sz)
          }

          // Key Named POIs
          val poiList =
            if (isIndiaMap) {
              listOf(
                Triple("KASHMIR", -52f, -196f),
                Triple("DELHI", 18f, -104f),
                Triple("JAIPUR", -122f, -138f),
                Triple("LUCKNOW", -2f, 2f),
                Triple("MUMBAI", -118f, 10f),
                Triple("KOLKATA", 66f, -58f),
                Triple("ASSAM", 178f, -92f),
                Triple("BENGALURU", -46f, 108f),
                Triple("ANDAMAN", 166f, 148f),
                Triple("CAPE", -54f, 206f),
              )
            } else {
              listOf(
                Triple("INTELLECT", -18f, -180f),
                Triple("FARMTOPIA", -72f, 6f),
                Triple("GRAV LABS", -158f, 168f),
                Triple("DECA", 24f, 172f),
                Triple("RUST", 188f, 22f),
              )
            }
          val poiStyle = TextStyle(color = Color.White, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
          for ((label, px, pz) in poiList) {
            val pos = toPx(px, pz)
            drawCircle(GoldenHour, radius = 2.6f, center = pos)
            drawText(textMeasurer, label, topLeft = Offset((pos.x + 3f).coerceAtMost(w - 42f), (pos.y - 6f).coerceIn(2f, h - 12f)), style = poiStyle)
          }

          // Breadcrumb trail
          if (hud.playerTrailMapPos.size >= 2) {
            val path =
              Path().apply {
                val p0 = toPx(hud.playerTrailMapPos.first().first, hud.playerTrailMapPos.first().second)
                moveTo(p0.x, p0.y)
                for (i in 1 until hud.playerTrailMapPos.size) {
                  val pt = toPx(hud.playerTrailMapPos[i].first, hud.playerTrailMapPos[i].second)
                  lineTo(pt.x, pt.y)
                }
              }
            drawPath(path, color = GoldenHour.copy(alpha = 0.8f), style = Stroke(width = 2.0f))
          }

          // Safe Zone circle
          val szPx = toPx(hud.safeZoneCenterX, hud.safeZoneCenterZ)
          val szRadPx = hud.safeZoneRadius * (w / 480f)
          drawCircle(
            color = if (hud.playerInsideSafeZone) ElectricCyan else SunsetCoral,
            radius = szRadPx,
            center = szPx,
            style = Stroke(width = 2.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))),
          )

          // Player marker & Auto-Sprint Target Pin
          val playerPx = toPx(hud.playerX, hud.playerZ)
          hud.mapAutoSprintTarget?.let { (tx, tz) ->
            val targetPx = toPx(tx, tz)
            drawLine(GoldenHour, playerPx, targetPx, strokeWidth = 2.0f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f)))
            drawCircle(ViceVoid, radius = 6.5f, center = targetPx)
            drawCircle(GoldenHour, radius = 4.2f, center = targetPx)
          }
          drawCircle(ViceVoid, radius = 6.5f, center = playerPx)
          drawCircle(PalmMint, radius = 4.5f, center = playerPx)
        }
      }

      // Speed Skills + Safe Zone Controls Column
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text("FF SPEED SKILLS", style = MaterialTheme.typography.labelSmall, color = GoldenHour, fontWeight = FontWeight.Bold)
        SkillToggleChip(
          label = "Kelly +6%",
          active = hud.skillKellyEnabled,
          onClick = onToggleSkillKelly,
          testTag = "skill_kelly_toggle",
        )
        SkillToggleChip(
          label = "DJ Alok +15%",
          active = hud.skillAlokEnabled,
          onClick = onToggleSkillAlok,
          testTag = "skill_alok_toggle",
        )
        SkillToggleChip(
          label = "Joseph +15%",
          active = hud.skillJosephEnabled,
          onClick = onToggleSkillJoseph,
          testTag = "skill_joseph_toggle",
        )
        Spacer(modifier = Modifier.height(2.dp))
        OutlinedButton(
          onClick = onShrinkSafeZone,
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
          modifier = Modifier.fillMaxWidth().height(34.dp).testTag("shrink_safe_zone_button"),
        ) {
          Text("SHRINK SAFE ZONE", color = ElectricCyan, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
        OutlinedButton(
          onClick = onResetRunProgress,
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
          modifier = Modifier.fillMaxWidth().height(34.dp).testTag("reset_run_stats_button"),
        ) {
          Text("RESET RUN STATS", color = TextSecondary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
        Text(
          text =
            if (hud.mapAutoSprintTarget != null) "Target pin set! Tap RESUME to auto-sprint there."
            else "Tap map to place Auto-Sprint pin (${if (hud.playerInsideSafeZone) "Safe" else "Outside Zone"}).",
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
          color = if (hud.playerInsideSafeZone) TextSecondary else SunsetCoral,
        )
      }
    }
  }
}

@Composable
private fun TacticalStatTile(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier
        .clip(RoundedCornerShape(10.dp))
        .background(ViceSurface)
        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
        .padding(horizontal = 8.dp, vertical = 6.dp),
  ) {
    Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp), color = TextSecondary)
    Text(value, style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp), color = accent, fontWeight = FontWeight.Bold, maxLines = 1)
  }
}

@Composable
private fun SkillToggleChip(
  label: String,
  active: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(10.dp))
        .background(if (active) PalmMint.copy(alpha = 0.22f) else ViceSurface)
        .border(1.dp, if (active) PalmMint else Color.White.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 10.dp, vertical = 7.dp)
        .testTag(testTag),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary, fontWeight = FontWeight.SemiBold)
    Text(if (active) "ON" else "OFF", style = MaterialTheme.typography.labelSmall, color = if (active) PalmMint else TextSecondary, fontWeight = FontWeight.Bold)
  }
}

