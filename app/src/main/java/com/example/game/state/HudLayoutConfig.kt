package com.example.game.state

import android.content.SharedPreferences

enum class HudElementId(
  val displayName: String,
  val shortTag: String,
  val categoryLabel: String,
  val buttonPromptName: String = displayName.lowercase(),
) {
  JOYSTICK("Movement Joystick", "JOYSTICK", "CONTROLS", "joystick"),
  SHOOT("Shoot / Fire Button", "SHOOT", "COMBAT", "fire"),
  SCOPE("ADS Scope Button", "SCOPE", "COMBAT", "scope"),
  JUMP("Jump / Parachute", "JUMP", "MOVEMENT", "jump"),
  SPRINT("Sprint Button", "SPRINT", "MOVEMENT", "sprint"),
  GLOO_WALL("Gloo Wall", "GLOO", "COMBAT", "gloo wall"),
  FRAG_GRENADE("Frag Grenade", "FRAG", "COMBAT", "frag grenade"),
  PUNCH("Punch Button", "PUNCH", "COMBAT", "punch"),
  KICK("Kick Button", "KICK", "COMBAT", "kick"),
  SIT("Sit / Crouch Button", "SIT", "MOVEMENT", "crouch"),
  SLEEP("Sleep / Prone Button", "SLEEP", "MOVEMENT", "prone"),
  CONTEXT_ACTION("Climb / Drive / Buy", "ACTION", "CONTROLS", "interact"),
  DRIVING_PAD("Steer Left / Right", "STEER", "VEHICLE", "steering"),
  DRIVING_PEDALS("Gas, Brake & Drift", "PEDALS", "VEHICLE", "pedals"),
  MINIMAP("Minimap Radar", "RADAR", "TOP HUD", "minimap"),
  STATUS_BAR("EP / HP Status Bar", "EP / HP", "TOP HUD", "HP bar"),
  VOICE_HUD("Mic & Speaker Bar", "VOICE", "TOP HUD", "voice"),
  TOP_UTILITIES("Alive / Kills / Settings", "TOP BAR", "TOP HUD", "top bar"),
  ACTION_PILLS("Weapon Slots & Loot", "WEAPONS", "COMBAT", "weapon panel"),
  LOBBY_UI("Lobby Panels & Icons", "LOBBY", "LOBBY", "lobby UI"),
  EMOTE("Emote Circle", "EMOTE", "SOCIAL", "emote"),
  QUICK_CHAT("Quick Chat Message", "CHAT", "SOCIAL", "chat"),
  PET_ACTION("Pet Action", "PET", "SOCIAL", "pet"),
  CAMERA_MODE("Camera Angle", "CAM", "TOP HUD", "camera"),
  MEDKIT("Medkit Button", "MEDKIT", "SURVIVAL", "medkit"),
  BACKPACK("Backpack Button", "BAG", "SURVIVAL", "backpack"),
  LEFT_FIRE("Left Fire Button", "L-FIRE", "COMBAT", "left fire"),
  HELP_UP("Help-Up Button", "HELP-UP", "SUPPORT", "help-up"),
  QUICK_SWAP("Quick Swap", "SWAP", "COMBAT", "quick weapon switch"),
  PING_MARK("Mark Location", "MARK", "SOCIAL", "pin"),
  RELOAD("Reload Button", "RELOAD", "COMBAT", "reload"),
  FREE_LOOK("Free Look Eye", "EYE", "CAMERA", "free look"),
  SMART_MSG("Smart Message", "SMART", "SOCIAL", "smart message"),
  SKILL_BAR("Skill Cooldowns", "SKILLS", "TOP HUD", "skill"),
  KILL_FEED("Feed & Map Alerts", "FEED", "BOTTOM HUD", "kill feed & alerts"),
  PRESET_SLOT("Preset Switch", "PRESET", "COMBAT", "preset"),
}

data class HudOffset(
  val normX: Float = 0f,
  val normY: Float = 0f,
)

data class HudLayoutConfig(
  val masterScale: Float = 1.0f,
  val elementScales: Map<HudElementId, Float> = emptyMap(),
  val elementOffsets: Map<HudElementId, HudOffset> = emptyMap(),
  val elementOpacities: Map<HudElementId, Float> = emptyMap(),
) {
  fun rawScale(id: HudElementId): Float =
    (elementScales[id] ?: 1.0f).coerceIn(MIN_ELEMENT_SCALE, MAX_ELEMENT_SCALE)

  fun effectiveScale(id: HudElementId): Float =
    (masterScale * rawScale(id)).coerceIn(MIN_EFFECTIVE_SCALE, MAX_EFFECTIVE_SCALE)

  fun offsetOf(id: HudElementId): HudOffset =
    elementOffsets[id] ?: HudOffset(0f, 0f)

  fun opacityOf(id: HudElementId): Float =
    (elementOpacities[id] ?: 1.0f).coerceIn(MIN_OPACITY, MAX_OPACITY)

  fun opacityPercentOf(id: HudElementId): Int =
    kotlin.math.round(opacityOf(id) * 100f).toInt().coerceIn(10, 100)

  fun sizePercentOf(id: HudElementId): Int =
    scaleToUiPercent(rawScale(id))

  fun withMasterScale(scale: Float): HudLayoutConfig =
    copy(masterScale = snapScale(scale).coerceIn(MIN_MASTER_SCALE, MAX_MASTER_SCALE))

  fun withElementScale(id: HudElementId, scale: Float): HudLayoutConfig {
    val snapped = snapScale(scale).coerceIn(MIN_ELEMENT_SCALE, MAX_ELEMENT_SCALE)
    val next = elementScales.toMutableMap()
    if (kotlin.math.abs(snapped - 1.0f) < 0.01f) {
      next.remove(id)
    } else {
      next[id] = snapped
    }
    return copy(elementScales = next)
  }

  fun withElementSizePercent(id: HudElementId, percent: Int): HudLayoutConfig =
    withElementScale(id, uiPercentToScale(percent))

  fun withElementOpacity(id: HudElementId, alpha: Float): HudLayoutConfig {
    val clamped = snapScale(alpha.coerceIn(MIN_OPACITY, MAX_OPACITY))
    val next = elementOpacities.toMutableMap()
    if (clamped >= 0.99f) {
      next.remove(id)
    } else {
      next[id] = clamped
    }
    return copy(elementOpacities = next)
  }

  fun withElementOffset(id: HudElementId, normX: Float, normY: Float): HudLayoutConfig {
    val cx = snapOffset(normX.coerceIn(MIN_OFFSET, MAX_OFFSET))
    val cy = snapOffset(normY.coerceIn(MIN_OFFSET, MAX_OFFSET))
    val next = elementOffsets.toMutableMap()
    if (kotlin.math.abs(cx) < 0.002f && kotlin.math.abs(cy) < 0.002f) {
      next.remove(id)
    } else {
      next[id] = HudOffset(cx, cy)
    }
    return copy(elementOffsets = next)
  }

  fun nudgeElementOffset(id: HudElementId, dNormX: Float, dNormY: Float): HudLayoutConfig {
    val cur = offsetOf(id)
    return withElementOffset(id, cur.normX + dNormX, cur.normY + dNormY)
  }

  fun resetElementOffset(id: HudElementId): HudLayoutConfig {
    if (!elementOffsets.containsKey(id)) return this
    val next = elementOffsets.toMutableMap()
    next.remove(id)
    return copy(elementOffsets = next)
  }

  fun resetElement(id: HudElementId): HudLayoutConfig {
    val nextScales = elementScales.toMutableMap().apply { remove(id) }
    val nextOffsets = elementOffsets.toMutableMap().apply { remove(id) }
    val nextOpacities = elementOpacities.toMutableMap().apply { remove(id) }
    return copy(
      elementScales = nextScales,
      elementOffsets = nextOffsets,
      elementOpacities = nextOpacities,
    )
  }

  fun resetAll(): HudLayoutConfig = DEFAULT

  fun serialize(): String {
    val parts = mutableListOf("MASTER=${formatScale(masterScale)}")
    for (id in HudElementId.entries) {
      val s = elementScales[id]
      if (s != null) {
        parts += "${id.name}=${formatScale(s)}"
      }
      val off = elementOffsets[id]
      if (off != null) {
        parts += "OFF_${id.name}=${formatOffset(off.normX)},${formatOffset(off.normY)}"
      }
      val op = elementOpacities[id]
      if (op != null) {
        parts += "OP_${id.name}=${formatScale(op)}"
      }
    }
    return parts.joinToString(";")
  }

  companion object {
    const val MIN_ELEMENT_SCALE = 0.55f
    const val MAX_ELEMENT_SCALE = 1.60f
    const val MIN_MASTER_SCALE = 0.65f
    const val MAX_MASTER_SCALE = 1.45f
    const val MIN_EFFECTIVE_SCALE = 0.50f
    const val MAX_EFFECTIVE_SCALE = 1.75f
    const val MIN_OFFSET = -0.88f
    const val MAX_OFFSET = 0.88f
    const val MIN_OPACITY = 0.10f
    const val MAX_OPACITY = 1.00f

    val DEFAULT = HudLayoutConfig()

    fun scaleToUiPercent(scale: Float): Int {
      val t = ((scale - MIN_ELEMENT_SCALE) / (MAX_ELEMENT_SCALE - MIN_ELEMENT_SCALE)).coerceIn(0f, 1f)
      return kotlin.math.round(10f + t * 90f).toInt().coerceIn(10, 100)
    }

    fun uiPercentToScale(percent: Int): Float {
      val t = ((percent.coerceIn(10, 100) - 10) / 90f).coerceIn(0f, 1f)
      return snapScale(MIN_ELEMENT_SCALE + t * (MAX_ELEMENT_SCALE - MIN_ELEMENT_SCALE))
    }

    private fun snapScale(value: Float): Float =
      kotlin.math.round(value * 100f) / 100f

    private fun snapOffset(value: Float): Float =
      kotlin.math.round(value * 1000f) / 1000f

    private fun formatScale(value: Float): String =
      String.format(java.util.Locale.US, "%.2f", value)

    private fun formatOffset(value: Float): String =
      String.format(java.util.Locale.US, "%.3f", value)

    fun deserialize(raw: String?): HudLayoutConfig {
      if (raw.isNullOrBlank()) return DEFAULT
      var master = 1.0f
      val scales = mutableMapOf<HudElementId, Float>()
      val offsets = mutableMapOf<HudElementId, HudOffset>()
      val opacities = mutableMapOf<HudElementId, Float>()
      for (token in raw.split(";")) {
        val eq = token.indexOf('=')
        if (eq <= 0 || eq >= token.length - 1) continue
        val key = token.substring(0, eq).trim()
        val valRaw = token.substring(eq + 1).trim()
        if (key == "MASTER") {
          val parsed = valRaw.toFloatOrNull() ?: continue
          if (!parsed.isFinite()) continue
          master = snapScale(parsed).coerceIn(MIN_MASTER_SCALE, MAX_MASTER_SCALE)
        } else if (key.startsWith("OFF_")) {
          val id = HudElementId.entries.firstOrNull { it.name == key.removePrefix("OFF_") } ?: continue
          val coords = valRaw.split(",")
          if (coords.size != 2) continue
          val ox = coords[0].trim().toFloatOrNull() ?: continue
          val oy = coords[1].trim().toFloatOrNull() ?: continue
          if (!ox.isFinite() || !oy.isFinite()) continue
          val cx = snapOffset(ox.coerceIn(MIN_OFFSET, MAX_OFFSET))
          val cy = snapOffset(oy.coerceIn(MIN_OFFSET, MAX_OFFSET))
          if (kotlin.math.abs(cx) >= 0.002f || kotlin.math.abs(cy) >= 0.002f) {
            offsets[id] = HudOffset(cx, cy)
          }
        } else if (key.startsWith("OP_")) {
          val id = HudElementId.entries.firstOrNull { it.name == key.removePrefix("OP_") } ?: continue
          val parsed = valRaw.toFloatOrNull() ?: continue
          if (!parsed.isFinite()) continue
          val clamped = snapScale(parsed.coerceIn(MIN_OPACITY, MAX_OPACITY))
          if (clamped < 0.99f) {
            opacities[id] = clamped
          }
        } else {
          val parsed = valRaw.toFloatOrNull() ?: continue
          if (!parsed.isFinite()) continue
          val id = HudElementId.entries.firstOrNull { it.name == key } ?: continue
          val clamped = snapScale(parsed).coerceIn(MIN_ELEMENT_SCALE, MAX_ELEMENT_SCALE)
          if (kotlin.math.abs(clamped - 1.0f) >= 0.01f) {
            scales[id] = clamped
          }
        }
      }
      return HudLayoutConfig(
        masterScale = master,
        elementScales = scales,
        elementOffsets = offsets,
        elementOpacities = opacities,
      )
    }

    fun presetForSlot(slot: Int): HudLayoutConfig =
      when (slot) {
        1 ->
          HudLayoutConfig(
            masterScale = 1.0f,
            elementScales = mapOf(HudElementId.SHOOT to 1.08f, HudElementId.JOYSTICK to 1.02f),
          )
        2 ->
          HudLayoutConfig(
            masterScale = 0.96f,
            elementScales = mapOf(HudElementId.SHOOT to 1.12f, HudElementId.SCOPE to 1.10f),
            elementOffsets = mapOf(HudElementId.MINIMAP to HudOffset(0.02f, 0f)),
          )
        3 ->
          HudLayoutConfig(
            masterScale = 1.02f,
            elementScales = mapOf(HudElementId.SHOOT to 1.16f, HudElementId.MINIMAP to 0.94f),
          )
        else -> DEFAULT
      }
  }
}

object HudLayoutStore {
  private const val KEY_HUD_LAYOUT_V1 = "hud_layout_config_v1"
  private const val KEY_HUD_SLOT_V1 = "hud_selected_slot_v1"
  private const val KEY_HUD_SLOT_PREFIX = "hud_layout_slot_"
  private const val KEY_HUD_CLOUD_PREFIX = "hud_cloud_slot_"

  fun load(prefs: SharedPreferences?): HudLayoutConfig {
    if (prefs == null) return HudLayoutConfig.DEFAULT
    return HudLayoutConfig.deserialize(prefs.getString(KEY_HUD_LAYOUT_V1, null))
  }

  fun save(prefs: SharedPreferences?, config: HudLayoutConfig) {
    prefs?.edit()?.putString(KEY_HUD_LAYOUT_V1, config.serialize())?.commit()
  }

  fun loadSlot(prefs: SharedPreferences?, slot: Int): HudLayoutConfig {
    val safeSlot = slot.coerceIn(1, 4)
    val raw = prefs?.getString("$KEY_HUD_SLOT_PREFIX$safeSlot", null)
    return if (!raw.isNullOrBlank()) {
      HudLayoutConfig.deserialize(raw)
    } else if (safeSlot == loadSelectedSlot(prefs)) {
      load(prefs)
    } else {
      HudLayoutConfig.presetForSlot(safeSlot)
    }
  }

  fun saveSlot(prefs: SharedPreferences?, slot: Int, config: HudLayoutConfig) {
    val safeSlot = slot.coerceIn(1, 4)
    val serialized = config.serialize()
    prefs?.edit()?.apply {
      putInt(KEY_HUD_SLOT_V1, safeSlot)
      putString("$KEY_HUD_SLOT_PREFIX$safeSlot", serialized)
      putString(KEY_HUD_LAYOUT_V1, serialized)
      commit()
    }
  }

  fun uploadSlotBackup(prefs: SharedPreferences?, slot: Int, config: HudLayoutConfig) {
    val safeSlot = slot.coerceIn(1, 4)
    prefs?.edit()?.putString("$KEY_HUD_CLOUD_PREFIX$safeSlot", config.serialize())?.commit()
  }

  fun loadSelectedSlot(prefs: SharedPreferences?): Int =
    (prefs?.getInt(KEY_HUD_SLOT_V1, 4) ?: 4).coerceIn(1, 4)

  fun saveSelectedSlot(prefs: SharedPreferences?, slot: Int) {
    prefs?.edit()?.putInt(KEY_HUD_SLOT_V1, slot.coerceIn(1, 4))?.commit()
  }
}
