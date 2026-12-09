package com.example.ui.hud

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.state.ClothStyle
import com.example.game.state.HairCustomization
import com.example.game.state.HeroCharacterModel
import com.example.game.state.HudSnapshot
import com.example.game.state.PantsStyle
import com.example.game.state.VaultCategory
import com.example.game.state.VaultItem
import com.example.game.state.VaultRarity
import com.example.game.state.VaultStore
import com.example.game.state.VaultSubCategory
import com.example.ui.theme.TacticalCondensedFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun FreeFireVaultScreen(
  hud: HudSnapshot,
  accountDisplayName: String = "",
  notchScreenEnabled: Boolean = true,
  onRotateHero: (Float) -> Unit,
  onOpenProfile: () -> Unit = {},
  onSelectHeroModel: (HeroCharacterModel) -> Unit = {},
  onSelectCloth: (ClothStyle) -> Boolean = { false },
  onSelectHair: (HairCustomization) -> Boolean = { false },
  onSelectPants: (PantsStyle) -> Boolean = { false },
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onClose)

  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  val scope = rememberCoroutineScope()
  val vaultPrefs = remember(context) {
    context.applicationContext.getSharedPreferences("vice_local_profile", Context.MODE_PRIVATE)
  }

  var vaultState by remember(vaultPrefs) { mutableStateOf(VaultStore.load(vaultPrefs)) }
  var selectedCategory by remember { mutableStateOf(VaultCategory.CHARACTER) }
  var selectedSubCategory by remember {
    mutableStateOf(VaultSubCategory.forCategory(VaultCategory.CHARACTER).first())
  }
  var rarityFilter by remember { mutableStateOf(VaultRarity.ALL) }
  var rarityMenuExpanded by remember { mutableStateOf(false) }
  var searchQuery by remember { mutableStateOf("") }
  var statusToast by remember { mutableStateOf<String?>(null) }

  // Pack download progress state
  var isDownloadingPacks by remember { mutableStateOf(false) }
  var downloadProgress by remember { mutableFloatStateOf(if (vaultState.downloadedAllOwned) 1f else 0f) }

  // Add Custom Vault Item dialog state
  var showAddItemDialog by remember { mutableStateOf(false) }

  val categoryScrollState = rememberScrollState()
  val displayName = accountDisplayName.ifBlank { "NS☞RAFTAR√②" }
  val subCategories = remember(selectedCategory) { VaultSubCategory.forCategory(selectedCategory) }
  val filteredItems = remember(vaultState, selectedCategory, selectedSubCategory, rarityFilter, searchQuery) {
    vaultState.filteredItems(selectedCategory, selectedSubCategory, rarityFilter, searchQuery)
  }
  val subCategoryTotal = remember(vaultState, selectedSubCategory) {
    vaultState.countForSubCategory(selectedSubCategory)
  }

  fun persistState(next: com.example.game.state.VaultState) {
    vaultState = next
    VaultStore.save(vaultPrefs, next)
  }

  fun startDownloadAllOwned() {
    if (isDownloadingPacks) return
    isDownloadingPacks = true
    downloadProgress = 0.08f
    statusToast = "Downloading all owned Vault resource packs..."
    scope.launch {
      while (downloadProgress < 1f) {
        delay(90)
        downloadProgress = (downloadProgress + 0.14f).coerceAtMost(1f)
      }
      isDownloadingPacks = false
      persistState(vaultState.copy(downloadedAllOwned = true))
      statusToast = "All owned items downloaded (100%)"
    }
  }

  LaunchedEffect(statusToast) {
    if (statusToast != null) {
      delay(2600)
      statusToast = null
    }
  }

  Box(modifier = modifier.fillMaxSize().testTag("vault_screen")) {
    // Left dark obsidian gradient behind Vault panels, right side transparent over 3D Hero stage
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.horizontalGradient(
              0.0f to Color(0xEC0A0C13),
              0.46f to Color(0xDC111420),
              0.56f to Color(0x4810121E),
              1.0f to Color(0x180B0D14),
            )
          )
          .pointerInput(Unit) {
            detectDragGestures { change, dragAmount ->
              change.consume()
              onRotateHero(dragAmount.x)
            }
          }
    )

    BoxWithConstraints(
      modifier =
        Modifier.fillMaxSize()
          .let { m -> if (notchScreenEnabled) m.windowInsetsPadding(WindowInsets.safeDrawing) else m }
    ) {
      val compact = maxHeight <= 500.dp || maxWidth <= 950.dp
      val headerH = if (compact) 30.dp else 36.dp
      val railW = if (compact) 96.dp else 116.dp
      val subRailW = if (compact) 46.dp else 54.dp
      val leftContentWidth = (maxWidth * 0.49f).coerceIn(330.dp, 460.dp)

      Column(modifier = Modifier.fillMaxSize()) {
        // ============================================================
        // TOP HEADER BAR (Profile + Gold + Diamond + Tier1 + Card + Download | >> Lookbook + VAULT + X)
        // ============================================================
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier =
            Modifier.fillMaxWidth()
              .height(headerH)
              .background(
                Brush.verticalGradient(listOf(Color(0xEB0E111B), Color(0xA6131724)))
              )
              .padding(horizontal = if (compact) 8.dp else 12.dp),
        ) {
          // Top-Left strip
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 11.dp),
          ) {
            // Profile Card
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
              modifier =
                Modifier.height(headerH - 4.dp)
                  .clip(RoundedCornerShape(3.dp))
                  .background(Color(0xCC181C2A))
                  .clickable(onClick = onOpenProfile)
                  .padding(end = 6.dp)
                  .testTag("vault_profile_button"),
            ) {
              ProfileHeartAvatar(levelText = "63", size = if (compact) 22.dp else 26.dp)
              Text(
                text = displayName,
                fontSize = if (compact) 9.5.sp else 11.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              HeroicWingEmblem(modifier = Modifier.size(if (compact) 15.dp else 18.dp))
            }

            // Gold Coin + amount
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp),
              modifier =
                Modifier.clickable {
                  statusToast = "Gold Coins: ${hud.playerCash} F"
                },
            ) {
              GoldFCoinIcon(modifier = Modifier.size(if (compact) 13.dp else 15.dp))
              Text(
                text = "${hud.playerCash}",
                fontFamily = TacticalCondensedFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (compact) 10.sp else 11.5.sp,
                color = TextPrimary,
              )
            }

            // Blue Diamond + 2+
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp),
              modifier =
                Modifier.clickable {
                  statusToast = "Diamonds: 2+"
                },
            ) {
              BlueDiamondIcon(modifier = Modifier.size(if (compact) 13.dp else 15.dp))
              Text(
                text = "2+",
                fontFamily = TacticalCondensedFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (compact) 10.sp else 11.5.sp,
                color = TextPrimary,
              )
            }

            // Crown Tier 1 Badge
            Box(
              modifier =
                Modifier.clickable {
                  statusToast = "Prime Tier 1 Active"
                }
            ) {
              CrownTierOneIcon(modifier = Modifier.size(if (compact) 16.dp else 19.dp))
            }

            // Membership Card Icon
            Box(
              modifier =
                Modifier.clickable {
                  statusToast = "Membership Card Active"
                }
            ) {
              MembershipCardIcon(modifier = Modifier.size(if (compact) 17.dp else 20.dp))
            }

            // Top Cloud Download + Gift badge dot
            Box(
              modifier =
                Modifier.size(if (compact) 20.dp else 23.dp)
                  .clickable { startDownloadAllOwned() }
                  .testTag("vault_header_download_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.CloudDownload,
                contentDescription = "Download Packs",
                tint = Color.White,
                modifier = Modifier.align(Alignment.Center).size(if (compact) 15.dp else 17.dp),
              )
              Box(
                modifier =
                  Modifier.align(Alignment.TopEnd)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(FFAmberOrange)
              )
            }
          }

          // Top-Right strip: >> Lookbook Preset + VAULT + X
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
          ) {
            // >> Outfit Lookbook / Quick Preset Switcher
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              modifier =
                Modifier.clip(RoundedCornerShape(3.dp))
                  .clickable {
                    val next = vaultState.cyclePreset()
                    persistState(next)
                    statusToast = "Outfit Preset ${next.activePresetIndex} Active"
                  }
                  .padding(horizontal = 4.dp, vertical = 2.dp)
                  .testTag("vault_quick_preset_button"),
            ) {
              VaultQuickPresetIcon(modifier = Modifier.width(if (compact) 28.dp else 32.dp).height(if (compact) 18.dp else 21.dp))
              Text(
                text = "P${vaultState.activePresetIndex}",
                fontFamily = TacticalCondensedFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                color = FFGoldBright,
              )
            }

            Text(
              text = "VAULT",
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = if (compact) 13.sp else 15.sp,
              letterSpacing = 1.sp,
              color = Color(0xFFF3F6FA),
            )

            // Cross X Close Button
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(if (compact) 28.dp else 34.dp)
                  .clip(RoundedCornerShape(2.dp))
                  .background(Color(0x55191D2B))
                  .border(0.7.dp, Color(0x44FFFFFF), RoundedCornerShape(2.dp))
                  .clickable(onClick = onClose)
                  .testTag("close_vault_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Close Vault",
                tint = Color(0xFFEBF0F7),
                modifier = Modifier.size(if (compact) 16.dp else 20.dp),
              )
            }
          }
        }

        // ============================================================
        // MAIN BODY: LEFT VAULT BROWSER + RIGHT 3D CHARACTER STAGE
        // ============================================================
        Row(modifier = Modifier.fillMaxSize()) {
          // ----------------------------------------------------------
          // LEFT HALF: Main Category Rail + Sub-Category Icons + Filter & 3-Column Grid
          // ----------------------------------------------------------
          Row(
            modifier =
              Modifier.width(leftContentWidth)
                .fillMaxHeight()
                .padding(top = 6.dp, start = if (compact) 6.dp else 10.dp, bottom = 6.dp),
          ) {
            // 1. Main Category Rail (FASHION, EMOTE [NEW], POSTURE, SKILL SKIN, COLLECTION, VEHICLE, PROFILE, OTHERS)
            Box(
              modifier =
                Modifier.width(railW)
                  .fillMaxHeight()
                  .background(Color(0x990D1018))
                  .border(0.6.dp, Color(0x28FFFFFF), RoundedCornerShape(2.dp)),
            ) {
              Column(
                modifier =
                  Modifier.fillMaxSize()
                    .verticalScroll(categoryScrollState)
                    .padding(bottom = 18.dp),
              ) {
                VaultCategory.entries.forEach { category ->
                  val isSelected = category == selectedCategory
                  Box(
                    modifier =
                      Modifier.fillMaxWidth()
                        .height(if (compact) 31.dp else 36.dp)
                        .clickable {
                          selectedCategory = category
                          selectedSubCategory = VaultSubCategory.forCategory(category).first()
                          rarityFilter = VaultRarity.ALL
                          searchQuery = ""
                          if (category == VaultCategory.EMOTE && !vaultState.emoteNewBadgeSeen) {
                            persistState(vaultState.copy(emoteNewBadgeSeen = true))
                          }
                        }
                        .testTag("vault_category_${category.name}"),
                  ) {
                    if (isSelected) {
                      Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val bar =
                          Path().apply {
                            moveTo(0f, 0f)
                            lineTo(w, 0f)
                            lineTo(w, h)
                            lineTo(w * 0.08f, h)
                            lineTo(0f, h * 0.72f)
                            close()
                          }
                        drawPath(bar, color = FFGoldBright)
                      }
                    }

                    Text(
                      text = category.label,
                      fontFamily = TacticalCondensedFontFamily,
                      fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                      fontSize = if (compact) 11.sp else 12.5.sp,
                      color = if (isSelected) Color(0xFF14161D) else Color(0xFFE7ECF5),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 10.dp),
                    )

                    if (category.defaultNewBadge && !vaultState.emoteNewBadgeSeen) {
                      Box(
                        modifier =
                          Modifier.align(Alignment.TopEnd)
                            .padding(top = 1.dp, end = 2.dp)
                            .background(FFGoldBright, RoundedCornerShape(1.5.dp))
                            .padding(horizontal = 4.dp, vertical = 0.5.dp),
                      ) {
                        Text(
                          text = "NEW",
                          fontFamily = TacticalCondensedFontFamily,
                          fontWeight = FontWeight.Black,
                          fontSize = 7.sp,
                          lineHeight = 7.sp,
                          color = Color(0xFF15161B),
                        )
                      }
                    }
                  }
                }
              }

              // Scroll indicator arrow at bottom of category rail
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(16.dp)
                    .background(Color(0xCC0D1018))
                    .clickable {
                      scope.launch {
                        categoryScrollState.animateScrollTo(categoryScrollState.maxValue)
                      }
                    },
              ) {
                Icon(
                  imageVector = Icons.Filled.KeyboardArrowDown,
                  contentDescription = "Scroll Categories",
                  tint = FFGoldBright,
                  modifier = Modifier.size(14.dp),
                )
              }
            }

            Spacer(modifier = Modifier.width(3.dp))

            // 2. Sub-Category Vertical Icon Column (with counts)
            Column(
              verticalArrangement = Arrangement.spacedBy(2.dp),
              modifier =
                Modifier.width(subRailW)
                  .fillMaxHeight()
                  .verticalScroll(rememberScrollState()),
            ) {
              subCategories.forEach { sub ->
                val isSubSelected = sub == selectedSubCategory
                val itemCount = vaultState.countForSubCategory(sub)
                Box(
                  modifier =
                    Modifier.fillMaxWidth()
                      .height(if (compact) 34.dp else 40.dp)
                      .background(
                        if (isSubSelected) Color(0xE61F222E) else Color(0xCC12151F),
                        RoundedCornerShape(1.5.dp),
                      )
                      .border(
                        width = if (isSubSelected) 1.5.dp else 0.6.dp,
                        color = if (isSubSelected) FFGoldBright else Color(0x36FFFFFF),
                        shape = RoundedCornerShape(1.5.dp),
                      )
                      .clickable { selectedSubCategory = sub }
                      .testTag("vault_sub_${sub.name}"),
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize().padding(bottom = 4.dp, end = 4.dp),
                  ) {
                    VaultSubCategoryGlyph(
                      subCategory = sub,
                      tint = if (isSubSelected) Color.White else Color(0xFFD5DCE8),
                      size = if (compact) 21.dp else 25.dp,
                    )
                  }
                  Text(
                    text = "$itemCount",
                    fontFamily = TacticalCondensedFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (compact) 8.5.sp else 9.5.sp,
                    color = if (isSubSelected) Color.White else Color(0xFFDCE3EF),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 3.dp, bottom = 1.dp),
                  )
                }
              }
            }

            Spacer(modifier = Modifier.width(4.dp))

            // 3. Filter Row (ALL RARITY + Search Bar) + 3-Column Item Grid
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth().height(if (compact) 24.dp else 28.dp),
              ) {
                // ALL RARITY Dropdown Selector
                Box(modifier = Modifier.weight(0.92f).fillMaxHeight()) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier =
                      Modifier.fillMaxSize()
                        .background(Color(0xD910131C), RoundedCornerShape(1.5.dp))
                        .border(0.7.dp, Color(0x45FFFFFF), RoundedCornerShape(1.5.dp))
                        .clickable { rarityMenuExpanded = true }
                        .testTag("vault_rarity_dropdown"),
                  ) {
                    Text(
                      text = rarityFilter.label,
                      fontFamily = TacticalCondensedFontFamily,
                      fontWeight = FontWeight.SemiBold,
                      fontSize = if (compact) 9.sp else 10.sp,
                      color = Color(0xFFF0F4FA),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f).padding(start = 6.dp),
                    )
                    Box(
                      contentAlignment = Alignment.Center,
                      modifier =
                        Modifier.fillMaxHeight()
                          .width(if (compact) 22.dp else 26.dp)
                          .background(Color(0xFFF3F5F8)),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.ArrowDropDown,
                        contentDescription = "Select Rarity",
                        tint = Color(0xFF151822),
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  }

                  DropdownMenu(
                    expanded = rarityMenuExpanded,
                    onDismissRequest = { rarityMenuExpanded = false },
                    modifier = Modifier.background(Color(0xF5151926)),
                  ) {
                    VaultRarity.entries.forEach { rarity ->
                      DropdownMenuItem(
                        text = {
                          Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                          ) {
                            Box(
                              modifier =
                                Modifier.size(8.dp)
                                  .background(Color(rarity.barColorHex), CircleShape)
                            )
                            Text(
                              text = rarity.label,
                              fontFamily = TacticalCondensedFontFamily,
                              fontWeight = if (rarity == rarityFilter) FontWeight.ExtraBold else FontWeight.Medium,
                              color = if (rarity == rarityFilter) FFGoldBright else Color.White,
                              fontSize = 12.sp,
                            )
                          }
                        },
                        onClick = {
                          rarityFilter = rarity
                          rarityMenuExpanded = false
                        },
                      )
                    }
                  }
                }

                // Search input + White Search button
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier =
                    Modifier.weight(1.08f)
                      .fillMaxHeight()
                      .background(Color(0xD910131C), RoundedCornerShape(1.5.dp))
                      .border(0.7.dp, Color(0x45FFFFFF), RoundedCornerShape(1.5.dp)),
                ) {
                  Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier.weight(1f).fillMaxHeight().padding(horizontal = 6.dp),
                  ) {
                    if (searchQuery.isEmpty()) {
                      Text(
                        text = selectedCategory.searchHint,
                        fontSize = if (compact) 8.5.sp else 9.5.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    BasicTextField(
                      value = searchQuery,
                      onValueChange = { searchQuery = it },
                      singleLine = true,
                      textStyle =
                        TextStyle(
                          color = Color.White,
                          fontSize = if (compact) 9.sp else 10.sp,
                          fontWeight = FontWeight.Medium,
                        ),
                      cursorBrush = SolidColor(FFGoldBright),
                      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                      keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                      modifier = Modifier.fillMaxWidth().testTag("vault_search_input"),
                    )
                  }
                  if (searchQuery.isNotEmpty()) {
                    Icon(
                      imageVector = Icons.Filled.Close,
                      contentDescription = "Clear Search",
                      tint = TextSecondary,
                      modifier =
                        Modifier.size(14.dp)
                          .clickable { searchQuery = "" }
                          .padding(1.dp),
                    )
                  }
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                      Modifier.fillMaxHeight()
                        .width(if (compact) 23.dp else 27.dp)
                        .background(Color(0xFFF3F5F8))
                        .clickable { focusManager.clearFocus() }
                        .testTag("vault_search_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Search,
                      contentDescription = "Search",
                      tint = Color(0xFF151822),
                      modifier = Modifier.size(15.dp),
                    )
                  }
                }
              }

              Spacer(modifier = Modifier.height(4.dp))

              // 3-Column Vault Item Grid (shows clean empty slot frames when 0 items so user can add their own!)
              LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                contentPadding = PaddingValues(bottom = 4.dp),
                modifier = Modifier.fillMaxSize().testTag("vault_items_grid"),
              ) {
                if (filteredItems.isNotEmpty()) {
                  items(filteredItems, key = { it.id }) { item ->
                    val isEquipped =
                      when {
                        item.id == "hero_char_classic" -> hud.selectedHeroModel == HeroCharacterModel.CLASSIC_GLB
                        item.id == "hero_char_fastrun" -> hud.selectedHeroModel == HeroCharacterModel.FAST_RUN_FBX
                        item.id.startsWith("cloth_") -> hud.equippedCloth.name == item.id.removePrefix("cloth_")
                        item.id.startsWith("bundle_") -> hud.equippedCloth.name == item.id.removePrefix("bundle_")
                        item.id.startsWith("outfit_") -> hud.equippedCloth.name == item.id.removePrefix("outfit_")
                        item.id.startsWith("hair_") -> hud.equippedHair.name == item.id.removePrefix("hair_")
                        item.id.startsWith("pants_") -> hud.equippedPants.name == item.id.removePrefix("pants_")
                        else -> vaultState.isEquipped(item)
                      }
                    val canDelete = item.id.startsWith("custom_")
                    VaultPopulatedItemCard(
                      item = item,
                      isEquipped = isEquipped,
                      canDelete = canDelete,
                      onClick = {
                        when {
                          item.id == "hero_char_classic" -> {
                            onSelectHeroModel(HeroCharacterModel.CLASSIC_GLB)
                            statusToast = "Selected: ${HeroCharacterModel.CLASSIC_GLB.displayName}"
                          }
                          item.id == "hero_char_fastrun" -> {
                            onSelectHeroModel(HeroCharacterModel.FAST_RUN_FBX)
                            statusToast = "Selected: ${HeroCharacterModel.FAST_RUN_FBX.displayName}"
                          }
                          item.id.startsWith("cloth_") || item.id.startsWith("bundle_") || item.id.startsWith("outfit_") -> {
                            val raw = item.id.substringAfter('_')
                            val style = runCatching { ClothStyle.valueOf(raw) }.getOrNull()
                            if (style != null) {
                              statusToast =
                                if (onSelectCloth(style)) "Equipped: ${style.displayName}"
                                else "Need ${style.price} Coins"
                            }
                          }
                          item.id.startsWith("hair_") -> {
                            val style = runCatching { HairCustomization.valueOf(item.id.removePrefix("hair_")) }.getOrNull()
                            if (style != null) {
                              statusToast =
                                if (onSelectHair(style)) "Equipped: ${style.displayName}"
                                else "Need ${style.price} Coins"
                            }
                          }
                          item.id.startsWith("pants_") -> {
                            val style = runCatching { PantsStyle.valueOf(item.id.removePrefix("pants_")) }.getOrNull()
                            if (style != null) {
                              statusToast =
                                if (onSelectPants(style)) "Equipped: ${style.displayName}"
                                else "Need ${style.price} Coins"
                            }
                          }
                          else -> {
                            val next = vaultState.toggleEquip(item)
                            persistState(next)
                            statusToast =
                              if (next.isEquipped(item)) "Equipped: ${item.name}"
                              else "Unequipped: ${item.name}"
                          }
                        }
                      },
                      onDelete = {
                        if (canDelete) {
                          val next = vaultState.removeCustomItem(item.id)
                          persistState(next)
                          statusToast = "Removed: ${item.name}"
                        }
                      },
                    )
                  }
                  // Trailing "+" slot so user can always add more items
                  item(key = "add_more_slot") {
                    VaultEmptySlotCard(
                      subCategory = selectedSubCategory,
                      showAddCue = true,
                      onClick = { showAddItemDialog = true },
                    )
                  }
                } else if (subCategoryTotal > 0 && (rarityFilter != VaultRarity.ALL || searchQuery.isNotBlank())) {
                  // Filter returned 0 matches
                  items(3) { idx ->
                    if (idx == 1) {
                      Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                          Modifier.fillMaxWidth()
                            .aspectRatio(0.76f)
                            .background(Color(0x99121520), RoundedCornerShape(2.dp))
                            .border(0.7.dp, Color(0x30FFFFFF), RoundedCornerShape(2.dp))
                            .padding(4.dp),
                      ) {
                        Text(
                          text = "NO MATCH",
                          fontFamily = TacticalCondensedFontFamily,
                          fontSize = 9.sp,
                          color = TextSecondary,
                          textAlign = TextAlign.Center,
                        )
                      }
                    } else {
                      Spacer(modifier = Modifier.aspectRatio(0.76f))
                    }
                  }
                } else {
                  // Clean 12-slot Free Fire 3-column grid shell ready for user's own items
                  items(12) { slotIndex ->
                    VaultEmptySlotCard(
                      subCategory = selectedSubCategory,
                      showAddCue = slotIndex == 0,
                      onClick = { showAddItemDialog = true },
                    )
                  }
                }
              }
            }
          }

          // ----------------------------------------------------------
          // RIGHT HALF: 3D Stage + Podium + DOWNLOAD / ALL OWNED ITEMS
          // ----------------------------------------------------------
          Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            // Status / Feedback banner when any icon/setting is tapped
            if (statusToast != null) {
              Box(
                modifier =
                  Modifier.align(Alignment.TopCenter)
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xD9161B29))
                    .border(0.9.dp, FFGoldBright.copy(alpha = 0.75f), RoundedCornerShape(3.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
              ) {
                Text(
                  text = statusToast.orEmpty(),
                  fontFamily = TacticalCondensedFontFamily,
                  fontWeight = FontWeight.Bold,
                  fontSize = 10.sp,
                  color = FFGoldBright,
                )
              }
            }

            // Hexagonal Podium under 3D Hero (bottom-right)
            VaultHexStagePodium(
              modifier =
                Modifier.align(Alignment.BottomCenter)
                  .padding(bottom = if (compact) 4.dp else 10.dp)
                  .width(if (compact) 230.dp else 290.dp)
                  .height(if (compact) 56.dp else 72.dp)
            )

            // Center-right DOWNLOAD Cloud + ALL OWNED ITEMS button (matching photo)
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(4.dp),
              modifier =
                Modifier.align(Alignment.Center)
                  .padding(bottom = if (compact) 24.dp else 44.dp),
            ) {
              Box(
                modifier =
                  Modifier.size(if (compact) 32.dp else 38.dp)
                    .clip(CircleShape)
                    .clickable { startDownloadAllOwned() }
                    .testTag("vault_stage_download_circle"),
              ) {
                if (vaultState.downloadedAllOwned && !isDownloadingPacks) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.92f), CircleShape),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.CloudDone,
                      contentDescription = "All Packs Downloaded",
                      tint = Color(0xFF1F2739),
                      modifier = Modifier.size(if (compact) 20.dp else 24.dp),
                    )
                  }
                } else {
                  VaultCloudDownloadCircleIcon(modifier = Modifier.fillMaxSize())
                }
              }

              Text(
                text =
                  when {
                    isDownloadingPacks -> "DOWNLOADING ${(downloadProgress * 100).toInt()}%"
                    vaultState.downloadedAllOwned -> "DOWNLOADED"
                    else -> "DOWNLOAD"
                  },
                fontFamily = TacticalCondensedFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = if (compact) 11.sp else 12.5.sp,
                letterSpacing = 0.8.sp,
                color = Color(0xFFF3F6FA),
              )

              if (isDownloadingPacks) {
                LinearProgressIndicator(
                  progress = { downloadProgress },
                  color = FFGoldBright,
                  trackColor = Color(0x55FFFFFF),
                  modifier = Modifier.width(120.dp).height(3.dp).clip(RoundedCornerShape(2.dp)),
                )
              }

              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier =
                  Modifier.clip(RoundedCornerShape(2.dp))
                    .background(Color(0xBF151824))
                    .border(0.8.dp, Color(0x66FFFFFF), RoundedCornerShape(2.dp))
                    .clickable { startDownloadAllOwned() }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("vault_all_owned_items_button"),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.size(12.dp)
                      .background(Color(0xFFF0F4FA), RoundedCornerShape(1.5.dp)),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Download,
                    contentDescription = null,
                    tint = Color(0xFF141824),
                    modifier = Modifier.size(10.dp),
                  )
                }
                Text(
                  text = if (vaultState.downloadedAllOwned) "ALL OWNED SYNCED" else "ALL OWNED ITEMS",
                  fontFamily = TacticalCondensedFontFamily,
                  fontWeight = FontWeight.Bold,
                  fontSize = if (compact) 9.5.sp else 10.5.sp,
                  letterSpacing = 0.5.sp,
                  color = Color(0xFFF2F5FA),
                )
              }
            }
          }
        }
      }
    }

    // Optional clean "Add Custom Item" dialog when tapping any empty Vault slot
    if (showAddItemDialog) {
      AddVaultItemDialog(
        category = selectedCategory,
        subCategory = selectedSubCategory,
        onAdd = { name, rarity ->
          val newItem =
            VaultItem(
              id = "custom_${System.currentTimeMillis()}",
              name = name.trim(),
              category = selectedCategory,
              subCategory = selectedSubCategory,
              rarity = rarity,
            )
          persistState(vaultState.addCustomItem(newItem))
          showAddItemDialog = false
          statusToast = "Added to ${selectedSubCategory.label}: ${newItem.name}"
        },
        onDismiss = { showAddItemDialog = false },
      )
    }
  }
}

@Composable
private fun VaultEmptySlotCard(
  subCategory: VaultSubCategory,
  showAddCue: Boolean,
  onClick: () -> Unit,
) {
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .aspectRatio(0.76f)
        .clip(RoundedCornerShape(2.dp))
        .background(
          Brush.verticalGradient(
            listOf(Color(0xB3161A26), Color(0xCC11141E), Color(0xE60B0D14))
          )
        )
        .border(0.6.dp, Color(0x2EFFFFFF), RoundedCornerShape(2.dp))
        .clickable(onClick = onClick)
        .testTag("vault_empty_slot"),
  ) {
    // Subtle Free Fire diagonal stripe watermark
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawLine(
        color = Color.White.copy(alpha = 0.04f),
        start = Offset(0f, size.height * 0.72f),
        end = Offset(size.width, size.height * 0.24f),
        strokeWidth = 10f,
      )
    }

    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.align(Alignment.Center).padding(4.dp),
    ) {
      if (showAddCue) {
        Icon(
          imageVector = Icons.Filled.Add,
          contentDescription = "Add Custom Item",
          tint = Color(0x66FFFFFF),
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = "ADD",
          fontFamily = TacticalCondensedFontFamily,
          fontWeight = FontWeight.Bold,
          fontSize = 8.sp,
          color = Color(0x66FFFFFF),
        )
      } else {
        VaultSubCategoryGlyph(
          subCategory = subCategory,
          tint = Color.White.copy(alpha = 0.14f),
          size = 24.dp,
        )
      }
    }

    // Subtle bottom Free Fire rarity bar track
    Box(
      modifier =
        Modifier.align(Alignment.BottomCenter)
          .fillMaxWidth()
          .height(2.5.dp)
          .background(Color(0x33FFFFFF))
    )
  }
}

@Composable
private fun VaultPopulatedItemCard(
  item: VaultItem,
  isEquipped: Boolean,
  canDelete: Boolean,
  onClick: () -> Unit,
  onDelete: () -> Unit,
) {
  val rarityColor = Color(item.rarity.barColorHex)
  val cardBgTint = Color(item.secondaryHex)
  val posterResId =
    when (item.drawableResName) {
      "img_char_classic_poster" -> R.drawable.img_char_classic_poster
      "img_char_fastrun_poster" -> R.drawable.img_char_fastrun_poster
      else -> 0
    }
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .aspectRatio(0.76f)
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(2.dp))
        .background(
          Brush.verticalGradient(
            listOf(cardBgTint.copy(alpha = 0.85f), Color(0xEB10131C))
          )
        )
        .border(
          width = if (isEquipped) 1.5.dp else 0.7.dp,
          color = if (isEquipped) FFGoldBright else Color(0x40FFFFFF),
          shape = RoundedCornerShape(2.dp),
        )
        .clickable(onClick = onClick)
        .testTag("vault_item_${item.id}"),
  ) {
    if (posterResId != 0) {
      Image(
        painter = painterResource(id = posterResId),
        contentDescription = item.name,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.verticalGradient(
                0.0f to Color.Transparent,
                0.55f to Color(0x220A0D14),
                1.0f to Color(0xEE080B12),
              )
            )
      )
    } else {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.align(Alignment.Center).padding(bottom = 14.dp),
      ) {
        VaultSubCategoryGlyph(
          subCategory = item.subCategory,
          tint = Color(item.accentHex).copy(alpha = 0.94f),
          size = 30.dp,
        )
      }
    }

    if (canDelete) {
      // Delete custom item button in top-left corner
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.align(Alignment.TopStart)
            .size(18.dp)
            .background(Color(0x88000000), RoundedCornerShape(bottomEnd = 4.dp))
            .clickable(onClick = onDelete),
      ) {
        Icon(
          imageVector = Icons.Filled.DeleteOutline,
          contentDescription = "Remove Item",
          tint = Color(0xBBFFFFFF),
          modifier = Modifier.size(11.dp),
        )
      }
    }

    if (isEquipped) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.align(Alignment.TopEnd)
            .size(18.dp)
            .background(FFGoldBright, RoundedCornerShape(bottomStart = 4.dp)),
      ) {
        Icon(
          imageVector = Icons.Filled.Check,
          contentDescription = "Equipped",
          tint = Color(0xFF14161D),
          modifier = Modifier.size(12.dp),
        )
      }
    }

    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
    ) {
      Text(
        text = item.name,
        fontFamily = TacticalCondensedFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 8.5.sp,
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp),
      )
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(3.dp)
            .background(rarityColor)
      )
    }
  }
}

@Composable
private fun AddVaultItemDialog(
  category: VaultCategory,
  subCategory: VaultSubCategory,
  onAdd: (String, VaultRarity) -> Unit,
  onDismiss: () -> Unit,
) {
  var itemName by remember { mutableStateOf("") }
  var selectedRarity by remember { mutableStateOf(VaultRarity.LEGENDARY) }

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.fillMaxSize()
        .background(Color(0xAA07090F))
        .clickable(onClick = onDismiss)
        .padding(16.dp),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier =
        Modifier.widthIn(max = 340.dp)
          .fillMaxWidth()
          .clip(RoundedCornerShape(4.dp))
          .background(Color(0xF5151926))
          .border(1.2.dp, FFGoldBright.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
          .clickable(enabled = false) {}
          .padding(14.dp),
    ) {
      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "ADD ${category.label} · ${subCategory.label.uppercase()}",
          fontFamily = TacticalCondensedFontFamily,
          fontWeight = FontWeight.ExtraBold,
          fontSize = 13.sp,
          color = FFGoldBright,
        )
        Icon(
          imageVector = Icons.Filled.Close,
          contentDescription = "Close",
          tint = Color.White,
          modifier = Modifier.size(18.dp).clickable(onClick = onDismiss),
        )
      }

      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(36.dp)
            .background(Color(0xFF0E111A), RoundedCornerShape(3.dp))
            .border(0.8.dp, Color(0x55FFFFFF), RoundedCornerShape(3.dp))
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.CenterStart,
      ) {
        if (itemName.isEmpty()) {
          Text(
            text = "Enter custom item name...",
            fontSize = 11.sp,
            color = TextSecondary,
          )
        }
        BasicTextField(
          value = itemName,
          onValueChange = { itemName = it },
          singleLine = true,
          textStyle = TextStyle(color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
          cursorBrush = SolidColor(FFGoldBright),
          modifier = Modifier.fillMaxWidth().testTag("vault_add_name_input"),
        )
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        VaultRarity.entries.filter { it != VaultRarity.ALL }.forEach { r ->
          val active = r == selectedRarity
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.weight(1f)
                .height(26.dp)
                .background(
                  if (active) Color(r.barColorHex).copy(alpha = 0.25f) else Color(0xFF10131C),
                  RoundedCornerShape(2.dp),
                )
                .border(
                  width = if (active) 1.2.dp else 0.6.dp,
                  color = if (active) Color(r.barColorHex) else Color(0x33FFFFFF),
                  shape = RoundedCornerShape(2.dp),
                )
                .clickable { selectedRarity = r },
          ) {
            Text(
              text = r.name.take(4),
              fontFamily = TacticalCondensedFontFamily,
              fontWeight = FontWeight.Bold,
              fontSize = 8.5.sp,
              color = if (active) Color(r.barColorHex) else TextSecondary,
            )
          }
        }
      }

      Row(
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Button(
          onClick = onDismiss,
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF282D3C), contentColor = Color.White),
          shape = RoundedCornerShape(3.dp),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        ) {
          Text("CANCEL", fontFamily = TacticalCondensedFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Button(
          onClick = { if (itemName.isNotBlank()) onAdd(itemName, selectedRarity) },
          enabled = itemName.isNotBlank(),
          colors = ButtonDefaults.buttonColors(containerColor = FFGoldBright, contentColor = Color(0xFF14161D)),
          shape = RoundedCornerShape(3.dp),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        ) {
          Text("ADD TO VAULT", fontFamily = TacticalCondensedFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
        }
      }
    }
  }
}
