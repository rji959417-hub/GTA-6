package com.example.ui.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.gl.WeaponGlbThumbnailRenderer
import com.example.game.state.ArmoryCatalog
import com.example.game.state.ArmoryCategory
import com.example.game.state.ArmoryPreviewMode
import com.example.game.state.ArmorySkinDef
import com.example.game.state.ArmoryStatDeltas
import com.example.game.state.ArmoryWeaponDef
import com.example.game.state.GunsmithMod
import com.example.game.state.HudSnapshot
import com.example.game.state.WeaponType
import com.example.ui.theme.TacticalCondensedFontFamily
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val ArmoryBgTop = Color(0xFF0A0D14)
private val ArmoryBgMid = Color(0xFF1A1520)
private val ArmoryBgFloor = Color(0xFF231B1C)
private val ArmoryGold = Color(0xFFF5AD1C)
private val ArmoryGoldBright = Color(0xFFFFCA3A)
private val ArmoryCyan = Color(0xFF28D5FF)
private val ArmoryGreenStat = Color(0xFF39D98A)
private val ArmoryRedStat = Color(0xFFE83A4E)
private val ArmoryCardDark = Color(0xCC131823)
private val ArmoryBorderSoft = Color(0x36FFFFFF)

@Composable
fun FreeFireArmoryScreen(
  hud: HudSnapshot,
  accountDisplayName: String,
  onSelectWeaponAndSkin: (weaponId: String, skinId: String) -> Unit,
  onToggleGunsmithMod: (GunsmithMod) -> Unit,
  onToggleFavoriteSkin: (skinId: String) -> Unit,
  onToggleLobbyWeapon: (weaponId: String, skinId: String) -> Unit,
  onArmoryPreviewChanged: (mode: ArmoryPreviewMode, weapon: WeaponType?, auraHex: Long) -> Unit,
  onArmoryCharacterDragYaw: (deltaRad: Float) -> Unit,
  onShareLoadout: (String) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val initialWeapon = remember(hud.armoryState.activeWeaponId) { ArmoryCatalog.weaponById(hud.armoryState.activeWeaponId) }
  var selectedCategory by remember { mutableStateOf(ArmoryCategory.GALLERY) }
  var selectedWeaponId by remember { mutableStateOf(initialWeapon.id) }
  var previewSkinId by remember {
    mutableStateOf(
      hud.armoryState.activeSkinByWeapon[initialWeapon.id] ?: initialWeapon.skins.first().id
    )
  }
  var showGunsmithDialog by remember { mutableStateOf(false) }
  var showDetailsDialog by remember { mutableStateOf(false) }
  var previewMode by remember { mutableStateOf(ArmoryPreviewMode.GUN_ONLY) }
  var showcaseYawDeg by remember { mutableFloatStateOf(0f) }
  var showcasePitchDeg by remember { mutableFloatStateOf(4f) }

  DisposableEffect(Unit) {
    onDispose {
      onArmoryPreviewChanged(ArmoryPreviewMode.GUN_ONLY, null, 0xFF28D5FFL)
    }
  }

  // Warm up all 11 real 3D GLB weapon thumbnails in parallel on background threads
  LaunchedEffect(Unit) {
    ArmoryCatalog.weapons.forEach { w ->
      val asset = w.skins.firstOrNull()?.modelAssetPath ?: w.weaponType.modelAssetPath
      if (!asset.isNullOrBlank()) {
        launch {
          WeaponGlbThumbnailRenderer.renderWeaponBitmap(
            context = context,
            assetPath = asset,
            widthPx = 280,
            heightPx = 120,
            yawDeg = 0f,
            pitchDeg = 4f,
            supersample = 1,
          )
        }
      }
    }
  }

  val categoryWeapons = remember(selectedCategory) { ArmoryCatalog.weaponsForCategory(selectedCategory) }
  val selectedWeapon =
    remember(selectedWeaponId, selectedCategory) {
      val exact = ArmoryCatalog.weaponById(selectedWeaponId)
      if (selectedCategory == ArmoryCategory.GALLERY || exact.category == selectedCategory) {
        exact
      } else {
        categoryWeapons.firstOrNull() ?: exact
      }
    }
  val selectedSkin =
    remember(selectedWeapon, previewSkinId) {
      selectedWeapon.skins.firstOrNull { it.id == previewSkinId }
        ?: selectedWeapon.skins.firstOrNull { it.id == hud.armoryState.activeSkinByWeapon[selectedWeapon.id] }
        ?: selectedWeapon.skins.first()
    }

  val isPreviewSkinOwned =
    selectedSkin.id in hud.armoryState.ownedSkinIds || selectedSkin.defaultOwned || selectedSkin.priceCoins <= 0
  val isEquippedWeaponAndSkin =
    hud.armoryState.activeWeaponId == selectedWeapon.id &&
      (hud.armoryState.activeSkinByWeapon[selectedWeapon.id] ?: selectedWeapon.skins.first().id) == selectedSkin.id
  val isSelectedGunHeldInLobby = hud.showGunInLobby && isEquippedWeaponAndSkin
  val effectivePreviewMode =
    if (selectedCategory != ArmoryCategory.GALLERY) {
      previewMode
    } else {
      ArmoryPreviewMode.GUN_ONLY
    }
  val isCharacterPreviewActive = effectivePreviewMode != ArmoryPreviewMode.GUN_ONLY

  LaunchedEffect(effectivePreviewMode, selectedWeapon.weaponType, selectedSkin.auraHex) {
    onArmoryPreviewChanged(effectivePreviewMode, selectedWeapon.weaponType, selectedSkin.auraHex)
  }

  var combinedDeltas = selectedSkin.deltas
  for (m in hud.armoryState.activeGunsmithMods) {
    combinedDeltas += m.deltas
  }
  val previewModifiers = remember(selectedSkin, hud.armoryState.activeGunsmithMods) {
    ArmoryCatalog.computeModifiers(selectedSkin, hud.armoryState.activeGunsmithMods)
  }

  BoxWithConstraints(
    modifier =
      modifier
        .fillMaxSize()
        .then(
          if (isCharacterPreviewActive) {
            Modifier
          } else {
            Modifier.background(Brush.verticalGradient(listOf(ArmoryBgTop, ArmoryBgMid, ArmoryBgFloor)))
          }
        )
        .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    val compact = maxHeight <= 490.dp || maxWidth <= 860.dp

    if (isCharacterPreviewActive) {
      // Keep exact dark Armory frame around the left columns, header & bottom strip while keeping the gun stage clear
      Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(
          brush =
            Brush.horizontalGradient(
              colorStops =
                arrayOf(
                  0.00f to ArmoryBgTop,
                  0.22f to ArmoryBgTop.copy(alpha = 0.88f),
                  0.31f to Color.Transparent,
                  0.92f to Color.Transparent,
                  1.00f to ArmoryBgTop.copy(alpha = 0.35f),
                ),
            ),
        )
        drawRect(
          brush =
            Brush.verticalGradient(
              colorStops =
                arrayOf(
                  0.00f to ArmoryBgTop,
                  0.13f to Color.Transparent,
                  0.82f to Color.Transparent,
                  0.90f to ArmoryBgFloor.copy(alpha = 0.92f),
                  1.00f to ArmoryBgFloor,
                ),
            ),
        )
        if (effectivePreviewMode == ArmoryPreviewMode.CHARACTER_FULL) {
          drawLine(
            color = Color(0x28FFFFFF),
            start = Offset(size.width * 0.30f, size.height * 0.72f),
            end = Offset(size.width * 0.94f, size.height * 0.72f),
            strokeWidth = 2f,
          )
        }
      }
    } else {
      // Ambient studio spotlight glow behind gun-only stage
      Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(
          brush =
            Brush.radialGradient(
              colors = listOf(Color(selectedSkin.auraHex).copy(alpha = 0.22f), Color.Transparent),
              center = Offset(size.width * 0.62f, size.height * 0.45f),
              radius = size.width * 0.44f,
            ),
        )
        drawLine(
          color = Color(0x28FFFFFF),
          start = Offset(size.width * 0.30f, size.height * 0.72f),
          end = Offset(size.width * 0.94f, size.height * 0.72f),
          strokeWidth = 2f,
        )
      }
    }

    Column(modifier = Modifier.fillMaxSize()) {
      // 1. TOP BAR (Player banner + Gold + Diamonds + VIP + ARMORY + Close)
      ArmoryTopHeader(
        hud = hud,
        accountDisplayName = accountDisplayName,
        compact = compact,
        onClose = onClose,
      )

      // 2. MAIN WORKSPACE
      Row(
        modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = if (compact) 6.dp else 10.dp),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
      ) {
        // 2A. LEFT CATEGORY RAIL (RIFLE, MARKSMAN RIFLE, MACHINE GUN, SMG, SHOTGUN, SNIPER, PISTOL, GALLERY)
        ArmoryCategoryRail(
          selectedCategory = selectedCategory,
          compact = compact,
          onSelectCategory = { cat ->
            selectedCategory = cat
            if (cat != ArmoryCategory.GALLERY) {
              val firstW = ArmoryCatalog.weaponsForCategory(cat).firstOrNull()
              if (firstW != null) {
                selectedWeaponId = firstW.id
                previewSkinId = hud.armoryState.activeSkinByWeapon[firstW.id] ?: firstW.skins.first().id
              }
            }
            dragReset@ run {
              showcaseYawDeg = 0f
              showcasePitchDeg = 4f
            }
          },
        )

        if (selectedCategory == ArmoryCategory.GALLERY) {
          // GALLERY MODE: Showcase all 11 real 3D GLB weapons with exact map colors & textures
          ArmoryGalleryPane(
            hud = hud,
            compact = compact,
            onSelectFromGallery = { weapon, skin ->
              selectedWeaponId = weapon.id
              previewSkinId = skin.id
              selectedCategory = weapon.category
              showcaseYawDeg = 0f
              showcasePitchDeg = 4f
              onSelectWeaponAndSkin(weapon.id, skin.id)
            },
            modifier = Modifier.weight(1f).fillMaxHeight(),
          )
        } else {
          // 2B. SECOND COLUMN: WEAPON LIST
          ArmoryWeaponColumn(
            weapons = categoryWeapons,
            selectedWeaponId = selectedWeapon.id,
            ownedSkins = hud.armoryState.ownedSkinIds,
            activeSkinMap = hud.armoryState.activeSkinByWeapon,
            compact = compact,
            onSelectWeapon = { weapon ->
              selectedWeaponId = weapon.id
              previewSkinId = hud.armoryState.activeSkinByWeapon[weapon.id] ?: weapon.skins.first().id
              showcaseYawDeg = 0f
              showcasePitchDeg = 4f
            },
          )

          // 2C. RIGHT STAGE + BOTTOM SKIN STRIP
          Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
          ) {
            // CENTER STAGE: Title + Showcase + Stats + Action Buttons
            Box(
              modifier =
                Modifier.weight(1f)
                  .fillMaxWidth()
                  .padding(top = if (compact) 2.dp else 6.dp),
            ) {
              // Top-left Title + Trait Badges
              Column(modifier = Modifier.align(Alignment.TopStart)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Box(
                    modifier =
                      Modifier.size(if (compact) 8.dp else 10.dp)
                        .background(Color(selectedSkin.accentHex), shape = RoundedCornerShape(2.dp)),
                  )
                  Text(
                    text = selectedSkin.name,
                    fontFamily = TacticalCondensedFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = if (compact) 17.sp else 21.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Box(
                  modifier =
                    Modifier.padding(top = 2.dp, bottom = 5.dp)
                      .width(if (compact) 170.dp else 230.dp)
                      .height(2.dp)
                      .background(
                        Brush.horizontalGradient(listOf(Color(selectedSkin.accentHex), Color.Transparent))
                      ),
                )
                // Trait Badges (e.g. DMG ▲, ROF ▲▲, RNG ▼)
                val traits = combinedDeltas.traitBadges()
                if (traits.isNotEmpty()) {
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    traits.forEach { (code, value, positive) ->
                      val badgeColor = if (positive) ArmoryGreenStat else ArmoryRedStat
                      val arrows = if (positive) "▲".repeat(value.coerceAtLeast(1)) else "▼".repeat((-value).coerceAtLeast(1))
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier =
                          Modifier.clip(RoundedCornerShape(4.dp))
                            .background(Color(0x9911151E))
                            .border(0.8.dp, badgeColor.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                      ) {
                        Text(
                          text = code,
                          fontFamily = TacticalCondensedFontFamily,
                          fontWeight = FontWeight.Bold,
                          fontSize = if (compact) 9.sp else 10.sp,
                          color = Color(0xFFDCE3F0),
                        )
                        Text(
                          text = arrows,
                          fontWeight = FontWeight.Black,
                          fontSize = if (compact) 9.sp else 10.sp,
                          color = badgeColor,
                        )
                      }
                    }
                  }
                }
              }

              // Top-right Share & Numeric Compare Details buttons
              Row(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.size(if (compact) 36.dp else 42.dp)
                      .clip(RoundedCornerShape(6.dp))
                      .background(ArmoryCardDark)
                      .border(1.dp, ArmoryBorderSoft, RoundedCornerShape(6.dp))
                      .clickable {
                        onShareLoadout("${selectedSkin.name} (${selectedWeapon.category.label.replace('\n', ' ')})")
                      },
                ) {
                  Icon(
                    Icons.Filled.Share,
                    contentDescription = "Share weapon loadout",
                    tint = Color.White,
                    modifier = Modifier.size(if (compact) 17.dp else 20.dp),
                  )
                }
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.size(if (compact) 36.dp else 42.dp)
                      .clip(RoundedCornerShape(6.dp))
                      .background(ArmoryCardDark)
                      .border(1.dp, ArmoryBorderSoft, RoundedCornerShape(6.dp))
                      .clickable { showDetailsDialog = true },
                ) {
                  Icon(
                    Icons.Filled.Tune,
                    contentDescription = "Weapon attribute details",
                    tint = Color.White,
                    modifier = Modifier.size(if (compact) 17.dp else 20.dp),
                  )
                }
              }

              // Center Interactive Stage: either live 3D Character drag-to-rotate or 360° GLB Gun Showcase
              Box(
                modifier =
                  Modifier.align(Alignment.Center)
                    .fillMaxWidth(0.78f)
                    .fillMaxHeight(if (compact) 0.66f else 0.70f)
                    .pointerInput(selectedWeapon.id, selectedSkin.id, isCharacterPreviewActive) {
                      detectDragGestures { _, dragAmount ->
                        if (isCharacterPreviewActive) {
                          onArmoryCharacterDragYaw(dragAmount.x * 0.011f)
                        } else {
                          showcaseYawDeg = (showcaseYawDeg + dragAmount.x * 0.65f) % 360f
                          showcasePitchDeg = (showcasePitchDeg + dragAmount.y * 0.25f).coerceIn(-24f, 24f)
                        }
                      }
                    },
                contentAlignment = Alignment.Center,
              ) {
                if (!isCharacterPreviewActive) {
                  RealWeaponGlbImage(
                    assetPath = selectedSkin.modelAssetPath ?: selectedWeapon.weaponType.modelAssetPath,
                    contentDescription = "${selectedSkin.name} 3D model preview",
                    yawDeg = showcaseYawDeg,
                    pitchDeg = showcasePitchDeg,
                    tiltDeg = -2f,
                    zoomFactor = 1.0f,
                    heroQuality = true,
                    showStudioGlow = true,
                    glowColor = Color(selectedSkin.auraHex),
                    modifier = Modifier.fillMaxSize(),
                  )
                }
              }

              // Bottom-left 8 Stat Bars (exact 2x4 grid)
              ArmoryStatsGrid(
                weapon = selectedWeapon,
                deltas = combinedDeltas,
                compact = compact,
                modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 4.dp),
              )

              // Bottom-right Control Cluster (Full Character, Half-Body Zoom, Toggle Lobby Gun, Favorite, EQUIPPED)
              ArmoryStageRightControls(
                hud = hud,
                selectedSkin = selectedSkin,
                isOwned = isPreviewSkinOwned,
                isEquipped = isEquippedWeaponAndSkin,
                previewMode = effectivePreviewMode,
                isSelectedGunHeldInLobby = isSelectedGunHeldInLobby,
                compact = compact,
                onToggleCharacterFull = {
                  previewMode =
                    if (previewMode == ArmoryPreviewMode.CHARACTER_FULL) {
                      ArmoryPreviewMode.GUN_ONLY
                    } else {
                      ArmoryPreviewMode.CHARACTER_FULL
                    }
                },
                onToggleCharacterZoomHalf = {
                  previewMode =
                    if (previewMode == ArmoryPreviewMode.CHARACTER_ZOOM_HALF) {
                      ArmoryPreviewMode.GUN_ONLY
                    } else {
                      ArmoryPreviewMode.CHARACTER_ZOOM_HALF
                    }
                },
                onToggleLobbyGun = { onToggleLobbyWeapon(selectedWeapon.id, selectedSkin.id) },
                onToggleFavorite = { onToggleFavoriteSkin(selectedSkin.id) },
                onPrimaryAction = { onSelectWeaponAndSkin(selectedWeapon.id, selectedSkin.id) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 4.dp),
              )
            }

            // BOTTOM HORIZONTAL SKIN + GUNSMITH STRIP
            ArmoryBottomSkinStrip(
              weapon = selectedWeapon,
              selectedSkinId = selectedSkin.id,
              equippedSkinId =
                if (hud.armoryState.activeWeaponId == selectedWeapon.id) {
                  hud.armoryState.activeSkinByWeapon[selectedWeapon.id]
                } else {
                  null
                },
              ownedSkins = hud.armoryState.ownedSkinIds,
              favoriteSkins = hud.armoryState.favoriteSkinIds,
              activeModCount = hud.armoryState.activeGunsmithMods.size,
              compact = compact,
              onOpenGunsmith = { showGunsmithDialog = true },
              onSelectSkin = { skin ->
                previewSkinId = skin.id
                showcaseYawDeg = 0f
                showcasePitchDeg = 4f
                val owned = skin.id in hud.armoryState.ownedSkinIds || skin.defaultOwned || skin.priceCoins <= 0
                if (owned) {
                  onSelectWeaponAndSkin(selectedWeapon.id, skin.id)
                }
              },
            )
          }
        }
      }
    }

    if (showGunsmithDialog) {
      GunsmithModsModal(
        hud = hud,
        weaponName = selectedSkin.name,
        onToggleMod = onToggleGunsmithMod,
        onClose = { showGunsmithDialog = false },
      )
    }

    if (showDetailsDialog) {
      ArmoryDetailsModal(
        weapon = selectedWeapon,
        skin = selectedSkin,
        deltas = combinedDeltas,
        modifiers = previewModifiers,
        onClose = { showDetailsDialog = false },
      )
    }
  }
}

@Composable
private fun ArmoryTopHeader(
  hud: HudSnapshot,
  accountDisplayName: String,
  compact: Boolean,
  onClose: () -> Unit,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .background(Brush.horizontalGradient(listOf(Color(0xE610131C), Color(0xD61A1624), Color(0xE60F131C))))
        .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 4.dp else 7.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // Left: Player Avatar + Lv 63 + Name + Rank + Gold Coins + Diamonds
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
          Modifier.clip(RoundedCornerShape(4.dp))
            .background(Color(0xB8181D29))
            .border(0.8.dp, ArmoryGold.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(if (compact) 26.dp else 32.dp)
              .clip(RoundedCornerShape(4.dp))
              .background(Brush.linearGradient(listOf(Color(0xFFF37AB2), Color(0xFF9E3CC4)))),
        ) {
          Icon(Icons.Filled.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Column {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = accountDisplayName.ifBlank { hud.heroPresetName },
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Black,
              fontSize = if (compact) 11.sp else 12.sp,
              color = Color.White,
              maxLines = 1,
            )
            Text(
              text = "LV.63",
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Bold,
              fontSize = 9.sp,
              color = Color(0xFF141414),
              modifier =
                Modifier.clip(RoundedCornerShape(3.dp))
                  .background(ArmoryGoldBright)
                  .padding(horizontal = 4.dp, vertical = 1.dp),
            )
          }
          Text(
            text = "S54 HEROIC · ${hud.npcDefeatedCount} KILLS",
            fontSize = if (compact) 8.sp else 9.sp,
            color = Color(0xFFB7C2D6),
            maxLines = 1,
          )
        }
        Icon(
          Icons.Filled.MilitaryTech,
          contentDescription = "Heroic Rank",
          tint = Color(0xFFFF4D5A),
          modifier = Modifier.size(if (compact) 18.dp else 22.dp),
        )
      }

      // Gold Coins Pill (preserves gun_shop_cash testTag)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier =
          Modifier.clip(RoundedCornerShape(4.dp))
            .background(Color(0xB8181D29))
            .border(0.8.dp, ArmoryGold.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.size(16.dp).clip(CircleShape).background(ArmoryGoldBright),
        ) {
          Text("F", fontWeight = FontWeight.Black, fontSize = 10.sp, color = Color(0xFF1B1404))
        }
        Text(
          text = "${hud.playerCash}",
          fontFamily = TacticalCondensedFontFamily,
          fontWeight = FontWeight.Black,
          fontSize = if (compact) 12.sp else 13.sp,
          color = Color.White,
          modifier = Modifier.testTag("gun_shop_cash"),
        )
      }

      // Diamonds Pill
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier =
          Modifier.clip(RoundedCornerShape(4.dp))
            .background(Color(0xB8181D29))
            .border(0.8.dp, ArmoryCyan.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
      ) {
        Icon(Icons.Filled.Diamond, contentDescription = "Diamonds", tint = ArmoryCyan, modifier = Modifier.size(15.dp))
        Text(
          text = "${hud.playerDiamonds}+",
          fontFamily = TacticalCondensedFontFamily,
          fontWeight = FontWeight.Black,
          fontSize = if (compact) 12.sp else 13.sp,
          color = Color.White,
        )
      }
    }

    // Right: VIP / Cloud Sync / ARMORY title / Close button
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      if (!compact) {
        Icon(Icons.Filled.CloudDone, contentDescription = "Synced", tint = Color(0xFF9EB0CC), modifier = Modifier.size(18.dp))
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier =
          Modifier.clip(RoundedCornerShape(4.dp))
            .background(Color(0x99161B26))
            .border(0.8.dp, ArmoryBorderSoft, RoundedCornerShape(4.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp),
      ) {
        Icon(
          Icons.AutoMirrored.Filled.MenuBook,
          contentDescription = null,
          tint = ArmoryGoldBright,
          modifier = Modifier.size(if (compact) 15.dp else 18.dp),
        )
        Text(
          text = "ARMORY",
          fontFamily = TacticalCondensedFontFamily,
          fontWeight = FontWeight.Black,
          fontSize = if (compact) 12.sp else 14.sp,
          color = Color.White,
        )
      }
      IconButton(
        onClick = onClose,
        modifier =
          Modifier.size(if (compact) 34.dp else 40.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xB8212633))
            .border(0.9.dp, Color(0x55FFFFFF), RoundedCornerShape(4.dp))
            .testTag("close_gun_shop_button"),
      ) {
        Icon(Icons.Filled.Close, contentDescription = "Close Armory", tint = Color.White)
      }
    }
  }
}

@Composable
private fun ArmoryCategoryRail(
  selectedCategory: ArmoryCategory,
  compact: Boolean,
  onSelectCategory: (ArmoryCategory) -> Unit,
) {
  val weaponCategories =
    ArmoryCategory.entries.filter { it != ArmoryCategory.GALLERY && ArmoryCatalog.weaponsForCategory(it).isNotEmpty() }
  Column(
    modifier = Modifier.width(if (compact) 76.dp else 94.dp).fillMaxHeight().padding(vertical = 4.dp),
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    LazyColumn(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 5.dp),
    ) {
      items(weaponCategories) { cat ->
        val selected = cat == selectedCategory
        val displayLabel = if (cat == ArmoryCategory.PISTOL) "TACTICAL\nGUN" else cat.label
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.fillMaxWidth()
              .height(if (compact) 34.dp else 42.dp)
              .clip(RoundedCornerShape(4.dp))
              .background(if (selected) ArmoryGold else Color(0xB8181D27))
              .border(
                width = if (selected) 1.2.dp else 0.7.dp,
                color = if (selected) Color(0xFFFFE07D) else Color(0x28FFFFFF),
                shape = RoundedCornerShape(4.dp),
              )
              .clickable { onSelectCategory(cat) }
              .padding(horizontal = 4.dp),
        ) {
          Text(
            text = displayLabel,
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = if (compact) 9.sp else 10.5.sp,
            lineHeight = if (compact) 10.sp else 11.5.sp,
            textAlign = TextAlign.Center,
            color = if (selected) Color(0xFF191306) else Color(0xFFD2DAE8),
          )
        }
      }
    }

    // Bottom Highlighted ALL (11) Gallery tab showing all real 3D GLB guns
    val isGallery = selectedCategory == ArmoryCategory.GALLERY
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
      modifier =
        Modifier.fillMaxWidth()
          .padding(top = 4.dp)
          .height(if (compact) 38.dp else 44.dp)
          .clip(RoundedCornerShape(4.dp))
          .background(
            Brush.horizontalGradient(
              if (isGallery) listOf(ArmoryGoldBright, ArmoryGold) else listOf(Color(0xFFB57C14), Color(0xFF704C0B))
            )
          )
          .border(1.dp, ArmoryGoldBright, RoundedCornerShape(4.dp))
          .clickable { onSelectCategory(ArmoryCategory.GALLERY) }
          .padding(horizontal = 4.dp),
    ) {
      Icon(Icons.Filled.GpsFixed, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
      Spacer(modifier = Modifier.width(3.dp))
      Text(
        text = "ALL ${ArmoryCatalog.weapons.size}",
        fontFamily = TacticalCondensedFontFamily,
        fontWeight = FontWeight.Black,
        fontSize = if (compact) 9.5.sp else 11.sp,
        color = Color.White,
      )
    }
  }
}

@Composable
private fun ArmoryWeaponColumn(
  weapons: List<ArmoryWeaponDef>,
  selectedWeaponId: String,
  ownedSkins: Set<String>,
  activeSkinMap: Map<String, String>,
  compact: Boolean,
  onSelectWeapon: (ArmoryWeaponDef) -> Unit,
) {
  LazyColumn(
    modifier = Modifier.width(if (compact) 92.dp else 114.dp).fillMaxHeight().padding(vertical = 4.dp),
    verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
  ) {
    items(weapons, key = { it.id }) { weapon ->
      val selected = weapon.id == selectedWeaponId
      val displaySkinId = activeSkinMap[weapon.id] ?: weapon.skins.first().id
      val displaySkin = weapon.skins.firstOrNull { it.id == displaySkinId } ?: weapon.skins.first()
      val ownedCount = weapon.skins.count { it.id in ownedSkins || it.defaultOwned }

      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(if (compact) 52.dp else 62.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(
              if (selected) Color(0xD82A2416) else Color(0xBD151A25)
            )
            .border(
              width = if (selected) 1.5.dp else 0.8.dp,
              color = if (selected) ArmoryGoldBright else Color(0x2EFFFFFF),
              shape = RoundedCornerShape(4.dp),
            )
            .clickable { onSelectWeapon(weapon) }
            .padding(horizontal = 6.dp, vertical = 4.dp),
      ) {
        Text(
          text = weapon.name,
          fontFamily = TacticalCondensedFontFamily,
          fontWeight = FontWeight.Black,
          fontSize = if (compact) 9.5.sp else 11.sp,
          color = if (selected) ArmoryGoldBright else Color(0xFFE3EAF5),
          maxLines = 1,
          modifier = Modifier.align(Alignment.TopStart),
        )
        RealWeaponGlbImage(
          assetPath = displaySkin.modelAssetPath ?: weapon.weaponType.modelAssetPath,
          contentDescription = weapon.name,
          tiltDeg = -4f,
          showStudioGlow = true,
          glowColor = if (selected) ArmoryGoldBright else Color(displaySkin.auraHex),
          modifier = Modifier.align(Alignment.Center).fillMaxWidth(0.92f).height(if (compact) 32.dp else 40.dp),
        )
        Text(
          text = "$ownedCount",
          fontFamily = TacticalCondensedFontFamily,
          fontWeight = FontWeight.Bold,
          fontSize = if (compact) 9.sp else 10.sp,
          color = Color(0xFFCAD3E4),
          modifier = Modifier.align(Alignment.BottomEnd),
        )
      }
    }
  }
}

@Composable
private fun ArmoryStatsGrid(
  weapon: ArmoryWeaponDef,
  deltas: ArmoryStatDeltas,
  compact: Boolean,
  modifier: Modifier = Modifier,
) {
  val b = weapon.baseStats
  Column(
    modifier =
      modifier
        .width(if (compact) 238.dp else 288.dp)
        .clip(RoundedCornerShape(6.dp))
        .background(Color(0x990D1119))
        .padding(horizontal = 8.dp, vertical = if (compact) 5.dp else 7.dp),
    verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 5.dp),
  ) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
      StatMeter("Damage", b.damage, deltas.damage, compact, Modifier.weight(1f))
      StatMeter("Rate of Fire", b.rateOfFire, deltas.rateOfFire, compact, Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
      StatMeter("Range", b.range, deltas.range, compact, Modifier.weight(1f))
      StatMeter("Accuracy", b.accuracy, deltas.accuracy, compact, Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
      StatMeter("Movement Speed", b.movementSpeed, deltas.movementSpeed, compact, Modifier.weight(1f))
      StatMeter("Magazine", b.magazine, deltas.magazine, compact, Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
      StatMeter("Reload Speed", b.reloadSpeed, deltas.reloadSpeed, compact, Modifier.weight(1f))
      StatMeter("Armor Penetration", b.armorPenetration, deltas.armorPenetration, compact, Modifier.weight(1f))
    }
  }
}

@Composable
private fun StatMeter(
  label: String,
  baseScore: Int,
  deltaSteps: Int,
  compact: Boolean,
  modifier: Modifier = Modifier,
) {
  val baseNorm = (baseScore / 100f).coerceIn(0f, 1f)
  val deltaNorm = (deltaSteps * 0.11f)
  val finalNorm = (baseNorm + deltaNorm).coerceIn(0f, 1f)

  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = label,
        fontSize = if (compact) 8.5.sp else 9.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = when {
          deltaSteps > 0 -> ArmoryGreenStat
          deltaSteps < 0 -> ArmoryRedStat
          else -> Color(0xFFDDE3EF)
        },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (deltaSteps != 0) {
        Text(
          text = if (deltaSteps > 0) "▲" else "▼",
          fontSize = if (compact) 8.sp else 9.sp,
          color = if (deltaSteps > 0) ArmoryGreenStat else ArmoryRedStat,
        )
      }
    }
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(if (compact) 3.5.dp else 4.5.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(Color(0x50FFFFFF)),
    ) {
      if (deltaSteps >= 0) {
        Box(
          modifier =
            Modifier.fillMaxHeight()
              .fillMaxWidth(finalNorm)
              .background(ArmoryGreenStat),
        )
        Box(
          modifier =
            Modifier.fillMaxHeight()
              .fillMaxWidth(baseNorm)
              .background(Color.White),
        )
      } else {
        Box(
          modifier =
            Modifier.fillMaxHeight()
              .fillMaxWidth(baseNorm)
              .background(ArmoryRedStat),
        )
        Box(
          modifier =
            Modifier.fillMaxHeight()
              .fillMaxWidth(finalNorm)
              .background(Color.White),
        )
      }
    }
  }
}

@Composable
private fun ArmoryStageRightControls(
  hud: HudSnapshot,
  selectedSkin: ArmorySkinDef,
  isOwned: Boolean,
  isEquipped: Boolean,
  previewMode: ArmoryPreviewMode,
  isSelectedGunHeldInLobby: Boolean,
  compact: Boolean,
  onToggleCharacterFull: () -> Unit,
  onToggleCharacterZoomHalf: () -> Unit,
  onToggleLobbyGun: () -> Unit,
  onToggleFavorite: () -> Unit,
  onPrimaryAction: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isFavorite = selectedSkin.id in hud.armoryState.favoriteSkinIds
  val fullActive = previewMode == ArmoryPreviewMode.CHARACTER_FULL
  val zoomHalfActive = previewMode == ArmoryPreviewMode.CHARACTER_ZOOM_HALF
  val circleSize = if (compact) 34.dp else 40.dp
  val iconSize = if (compact) 17.dp else 20.dp

  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.End,
    verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp),
  ) {
    // Icon Trio: Full 3D Character w/ Gun | Half-Body Close-Up Zoom | Toggle Gun in Lobby Hand
    Row(horizontalArrangement = Arrangement.spacedBy(0.dp), verticalAlignment = Alignment.CenterVertically) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(48.dp)
            .testTag("armory_character_full_button")
            .clickable { onToggleCharacterFull() },
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(circleSize)
              .clip(CircleShape)
              .background(if (fullActive) Color(0xD9332A14) else Color(0x9912161F))
              .border(if (fullActive) 1.6.dp else 1.dp, if (fullActive) ArmoryGoldBright else ArmoryBorderSoft, CircleShape),
        ) {
          Icon(
            Icons.Filled.Person,
            contentDescription = if (fullActive) "Hide full character preview" else "Show full character holding gun",
            tint = if (fullActive) ArmoryGoldBright else Color(0xFFB6C0D4),
            modifier = Modifier.size(iconSize),
          )
        }
      }

      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(48.dp)
            .testTag("armory_character_zoom_button")
            .clickable { onToggleCharacterZoomHalf() },
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(circleSize)
              .clip(CircleShape)
              .background(if (zoomHalfActive) Color(0xD9122F3D) else Color(0x9912161F))
              .border(if (zoomHalfActive) 1.6.dp else 1.dp, if (zoomHalfActive) ArmoryCyan else ArmoryBorderSoft, CircleShape),
        ) {
          Icon(
            Icons.Filled.Visibility,
            contentDescription = if (zoomHalfActive) "Exit character zoom" else "Zoom character half body",
            tint = if (zoomHalfActive) ArmoryCyan else Color(0xFFB6C0D4),
            modifier = Modifier.size(iconSize),
          )
        }
      }

      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(48.dp)
            .testTag("armory_lobby_gun_toggle_button")
            .clickable { onToggleLobbyGun() },
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(circleSize)
              .clip(CircleShape)
              .background(if (isSelectedGunHeldInLobby) Color(0xD913353D) else Color(0x9912161F))
              .border(
                if (isSelectedGunHeldInLobby) 1.6.dp else 1.dp,
                if (isSelectedGunHeldInLobby) ArmoryGoldBright else ArmoryBorderSoft,
                CircleShape,
              ),
        ) {
          Icon(
            Icons.Filled.ZoomIn,
            contentDescription = if (isSelectedGunHeldInLobby) "Remove gun from lobby hand" else "Hold gun in lobby",
            tint = if (isSelectedGunHeldInLobby) ArmoryGoldBright else Color(0xFF9AA5BA),
            modifier = Modifier.size(iconSize),
          )
        }
      }
    }

    // Favorite Toggle + EQUIPPED / EQUIP / BUY Button
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(if (compact) 36.dp else 42.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xC0141822))
            .border(1.dp, if (isFavorite) Color(0xFFFF66B8) else ArmoryBorderSoft, RoundedCornerShape(4.dp))
            .clickable { onToggleFavorite() },
      ) {
        Icon(
          if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
          contentDescription = "Favorite weapon skin",
          tint = if (isFavorite) Color(0xFFFF66B8) else Color(0xFFD1D7E4),
          modifier = Modifier.size(if (compact) 18.dp else 21.dp),
        )
      }

      val btnBg =
        when {
          isEquipped -> Color(0xFF474E5E)
          isOwned -> ArmoryGold
          else -> Color(0xFFE09E1B)
        }
      val btnText =
        when {
          isEquipped -> "EQUIPPED"
          isOwned -> "EQUIP"
          else -> "BUY $${selectedSkin.priceCoins}"
        }
      Button(
        onClick = onPrimaryAction,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = btnBg,
            contentColor = if (isEquipped) Color(0xFFD5DCE9) else Color(0xFF141106),
          ),
        shape = RoundedCornerShape(4.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
        modifier = Modifier.height(if (compact) 36.dp else 42.dp).width(if (compact) 108.dp else 128.dp),
      ) {
        Text(
          text = btnText,
          fontFamily = TacticalCondensedFontFamily,
          fontWeight = FontWeight.Black,
          fontSize = if (compact) 12.sp else 14.sp,
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun ArmoryBottomSkinStrip(
  weapon: ArmoryWeaponDef,
  selectedSkinId: String,
  equippedSkinId: String?,
  ownedSkins: Set<String>,
  favoriteSkins: Set<String>,
  activeModCount: Int,
  compact: Boolean,
  onOpenGunsmith: () -> Unit,
  onSelectSkin: (ArmorySkinDef) -> Unit,
) {
  val cardW = if (compact) 104.dp else 124.dp
  val cardH = if (compact) 54.dp else 64.dp

  LazyRow(
    modifier = Modifier.fillMaxWidth().padding(bottom = if (compact) 5.dp else 8.dp),
    horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
  ) {
    // 1. Gunsmith Card (matching blue-glowing first card in screenshot)
    item(key = "gunsmith_card") {
      val currentPreviewSkin = weapon.skins.firstOrNull { it.id == selectedSkinId } ?: weapon.skins.first()
      Box(
        modifier =
          Modifier.width(cardW)
            .height(cardH)
            .clip(RoundedCornerShape(4.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF1B3A69), Color(0xFF0E1B33))))
            .border(1.4.dp, ArmoryCyan, RoundedCornerShape(4.dp))
            .clickable { onOpenGunsmith() }
            .padding(4.dp),
      ) {
        RealWeaponGlbImage(
          assetPath = currentPreviewSkin.modelAssetPath ?: weapon.weaponType.modelAssetPath,
          contentDescription = "Gunsmith ${weapon.name}",
          showStudioGlow = true,
          glowColor = ArmoryCyan,
          modifier = Modifier.align(Alignment.Center).fillMaxWidth(0.90f).height(if (compact) 34.dp else 42.dp),
        )
        Row(
          modifier = Modifier.align(Alignment.BottomCenter),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          Icon(Icons.Filled.Build, contentDescription = null, tint = ArmoryCyan, modifier = Modifier.size(10.dp))
          Text(
            text = if (activeModCount > 0) "Gunsmith ($activeModCount)" else "Gunsmith",
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = if (compact) 10.sp else 11.sp,
            color = Color.White,
          )
        }
      }
    }

    // 2. Skin Cards for Selected Weapon
    items(weapon.skins, key = { it.id }) { skin ->
      val isSelected = skin.id == selectedSkinId
      val isEquipped = skin.id == equippedSkinId
      val isOwned = skin.id in ownedSkins || skin.defaultOwned || skin.priceCoins <= 0
      val isFav = skin.id in favoriteSkins

      Box(
        modifier =
          Modifier.width(cardW)
            .height(cardH)
            .clip(RoundedCornerShape(4.dp))
            .background(if (isSelected) Color(0xDF232128) else Color(0xB8141821))
            .border(
              width = if (isSelected) 1.6.dp else 0.8.dp,
              color = if (isSelected) ArmoryGoldBright else Color(0x36FFFFFF),
              shape = RoundedCornerShape(4.dp),
            )
            .clickable { onSelectSkin(skin) }
            .padding(4.dp),
      ) {
        RealWeaponGlbImage(
          assetPath = skin.modelAssetPath ?: weapon.weaponType.modelAssetPath,
          contentDescription = skin.name,
          showStudioGlow = true,
          glowColor = if (isSelected) ArmoryGoldBright else Color(skin.auraHex),
          modifier = Modifier.align(Alignment.Center).fillMaxWidth(0.92f).height(if (compact) 38.dp else 46.dp),
        )
        if (!isOwned) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier =
              Modifier.align(Alignment.TopStart)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xCC0D111A))
                .padding(horizontal = 4.dp, vertical = 1.dp),
          ) {
            Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = ArmoryGoldBright, modifier = Modifier.size(9.dp))
            Text(
              text = "$${skin.priceCoins}",
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Bold,
              fontSize = 8.5.sp,
              color = ArmoryGoldBright,
            )
          }
        } else if (isFav) {
          Icon(
            Icons.Filled.Favorite,
            contentDescription = "Favorite",
            tint = Color(0xFFFF66B8),
            modifier = Modifier.align(Alignment.TopStart).size(11.dp),
          )
        }
        if (isEquipped) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.align(Alignment.BottomEnd)
                .size(16.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(ArmoryGoldBright),
          ) {
            Icon(Icons.Filled.Check, contentDescription = "Equipped", tint = Color(0xFF141106), modifier = Modifier.size(12.dp))
          }
        }
      }
    }
  }
}

@Composable
private fun ArmoryGalleryPane(
  hud: HudSnapshot,
  compact: Boolean,
  onSelectFromGallery: (ArmoryWeaponDef, ArmorySkinDef) -> Unit,
  modifier: Modifier = Modifier,
) {
  val allPairs =
    remember(hud.armoryState.ownedSkinIds, hud.armoryState.favoriteSkinIds) {
      ArmoryCatalog.weapons
        .flatMap { w -> w.skins.map { s -> w to s } }
        .sortedWith(
          compareByDescending<Pair<ArmoryWeaponDef, ArmorySkinDef>> { (_, s) ->
            s.id in hud.armoryState.favoriteSkinIds
          }.thenByDescending { (_, s) -> s.id in hud.armoryState.ownedSkinIds || s.defaultOwned }
        )
    }

  Column(modifier = modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "ARMORY GALLERY · ALL WEAPONS & SKINS",
        fontFamily = TacticalCondensedFontFamily,
        fontWeight = FontWeight.Black,
        fontSize = if (compact) 14.sp else 17.sp,
        color = ArmoryGoldBright,
      )
      Text(
        text = "${hud.armoryState.ownedSkinIds.size}/${allPairs.size} UNLOCKED",
        fontFamily = TacticalCondensedFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = if (compact) 11.sp else 12.sp,
        color = Color(0xFFC8D2E3),
      )
    }
    LazyVerticalGrid(
      columns = GridCells.Adaptive(minSize = if (compact) 150.dp else 185.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      items(allPairs, key = { (_, s) -> s.id }) { (weapon, skin) ->
        val owned = skin.id in hud.armoryState.ownedSkinIds || skin.defaultOwned || skin.priceCoins <= 0
        val equipped =
          hud.armoryState.activeWeaponId == weapon.id &&
            hud.armoryState.activeSkinByWeapon[weapon.id] == skin.id
        Column(
          modifier =
            Modifier.clip(RoundedCornerShape(6.dp))
              .background(if (equipped) Color(0xCC241D14) else Color(0xC2131823))
              .border(1.dp, if (equipped) ArmoryGoldBright else ArmoryBorderSoft, RoundedCornerShape(6.dp))
              .clickable { onSelectFromGallery(weapon, skin) }
              .padding(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = skin.name,
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Black,
              fontSize = 11.sp,
              color = if (equipped) ArmoryGoldBright else Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            Text(
              text = if (equipped) "EQP" else if (owned) "OWNED" else "$${skin.priceCoins}",
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Bold,
              fontSize = 9.5.sp,
              color = if (equipped) ArmoryGoldBright else if (owned) ArmoryGreenStat else ArmoryCyan,
            )
          }
          RealWeaponGlbImage(
            assetPath = skin.modelAssetPath ?: weapon.weaponType.modelAssetPath,
            contentDescription = skin.name,
            showStudioGlow = true,
            glowColor = if (equipped) ArmoryGoldBright else Color(0xFF9FB2CC),
            modifier = Modifier.fillMaxWidth().height(if (compact) 62.dp else 78.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun GunsmithModsModal(
  hud: HudSnapshot,
  weaponName: String,
  onToggleMod: (GunsmithMod) -> Unit,
  onClose: () -> Unit,
) {
  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Color(0xBD080B12))
        .clickable { onClose() }
        .padding(16.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier =
        Modifier.width(440.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(Color(0xFF141A26))
          .border(1.4.dp, ArmoryCyan, RoundedCornerShape(10.dp))
          .clickable(enabled = false) {}
          .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = "GUNSMITH WORKSHOP",
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = 17.sp,
            color = ArmoryCyan,
          )
          Text(
            text = "Attach tactical upgrades to $weaponName",
            fontSize = 11.sp,
            color = Color(0xFFB7C2D6),
          )
        }
        IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
          Icon(Icons.Filled.Close, contentDescription = "Close Gunsmith", tint = Color.White)
        }
      }

      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        GunsmithMod.entries.forEach { mod ->
          val owned = mod in hud.armoryState.ownedGunsmithMods
          val active = mod in hud.armoryState.activeGunsmithMods
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(if (active) Color(0xFF19304D) else Color(0xFF10141E))
                .border(1.dp, if (active) ArmoryCyan else ArmoryBorderSoft, RoundedCornerShape(6.dp))
                .clickable { onToggleMod(mod) }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = mod.label,
                fontFamily = TacticalCondensedFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 13.sp,
                color = Color.White,
              )
              Text(text = mod.statHint, fontSize = 10.5.sp, color = ArmoryGreenStat)
            }
            Text(
              text = when {
                active -> "ACTIVE"
                owned -> "EQUIP"
                else -> "BUY $${mod.priceCoins}"
              },
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Black,
              fontSize = 11.5.sp,
              color = if (active) Color(0xFF0A1420) else Color(0xFF141106),
              modifier =
                Modifier.clip(RoundedCornerShape(4.dp))
                  .background(if (active) ArmoryCyan else ArmoryGoldBright)
                  .padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ArmoryDetailsModal(
  weapon: ArmoryWeaponDef,
  skin: ArmorySkinDef,
  deltas: ArmoryStatDeltas,
  modifiers: com.example.game.state.ArmoryCombatModifiers,
  onClose: () -> Unit,
) {
  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Color(0xBD080B12))
        .clickable { onClose() }
        .padding(16.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier =
        Modifier.width(420.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(Color(0xFF141A26))
          .border(1.2.dp, ArmoryGoldBright, RoundedCornerShape(10.dp))
          .clickable(enabled = false) {}
          .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${skin.name} · COMBAT SPECS",
          fontFamily = TacticalCondensedFontFamily,
          fontWeight = FontWeight.Black,
          fontSize = 16.sp,
          color = ArmoryGoldBright,
        )
        IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
          Icon(Icons.Filled.Close, contentDescription = "Close Details", tint = Color.White)
        }
      }
      Text(text = skin.subtitle, fontSize = 11.sp, color = Color(0xFFB7C2D6))
      val wt = weapon.weaponType
      val dmgPerShot = (wt.damage * modifiers.damageMult).roundToInt()
      val magCap = (wt.magazineSize * modifiers.magazineMult).roundToInt().coerceAtLeast(1)
      val rofPct = ((1f / modifiers.fireIntervalMult) * 100f).roundToInt()
      val armorPenPct = (modifiers.armorPenetrationRatio * 100f).roundToInt()
      val rangeMeters = (wt.range * modifiers.rangeMult).roundToInt()
      val rows =
        listOf(
          "Damage / Shot" to "$dmgPerShot (${fmtDelta(deltas.damage)})",
          "Fire Rate Multiplier" to "$rofPct% (${fmtDelta(deltas.rateOfFire)})",
          "Effective Range" to "${rangeMeters}m (${fmtDelta(deltas.range)})",
          "Magazine Capacity" to "$magCap rds (${fmtDelta(deltas.magazine)})",
          "Armor Penetration" to "$armorPenPct% (${fmtDelta(deltas.armorPenetration)})",
          "Movement Speed" to "${(modifiers.moveSpeedMult * 100f).roundToInt()}% (${fmtDelta(deltas.movementSpeed)})",
        )
      rows.forEach { (k, v) ->
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(4.dp))
              .background(Color(0xFF10141E))
              .padding(horizontal = 10.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(text = k, fontSize = 11.sp, color = Color(0xFFC4CDDF))
          Text(
            text = v,
            fontFamily = TacticalCondensedFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = ArmoryGoldBright,
          )
        }
      }
    }
  }
}

private fun fmtDelta(delta: Int): String =
  when {
    delta > 0 -> "+$delta"
    delta < 0 -> "$delta"
    else -> "BASE"
  }
