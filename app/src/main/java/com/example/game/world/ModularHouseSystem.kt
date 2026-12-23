package com.example.game.world

import com.example.game.math.AabbCollider
import com.example.game.state.GameMapId
import com.example.game.state.LootItemKind
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Exact Kotlin/OpenGL ES port of `/houses.js` (kept untouched at workspace root).
 * Constants, specs, opening cutouts, stair geometry, balconies, parapets, gable roofs,
 * props, loot points, palettes, and world-space AABB colliders match `/houses.js` 1:1.
 */
object ModularHouseSystem {
  const val FLOOR_H = 3.0f
  const val WALL_T = 0.2f
  const val INNER_T = 0.15f
  const val SLAB_T = 0.25f
  const val STEP_RISE = 0.2f
  const val STEP_RUN = 0.28f
  val STEPS_PER_FLIGHT: Int = (FLOOR_H / STEP_RISE).roundToInt() // 15 steps = one floor
  const val PARAPET_H = 1.0f
  const val RAIL_H = 1.0f

  const val CHARACTER_STEP_UP = 0.35f
  const val MIN_HOUSE_GAP_M = 12.0f
  const val INTERIOR_LIGHT_ACTIVATION_M = 25.0f
  const val MAX_LIGHTS_PER_HOUSE = 2
  const val STREAM_ADD_DIST_M = 200.0f
  const val STREAM_REMOVE_DIST_M = 300.0f
  const val FLOOR_PAD_DROP_M = 0.14f
  const val HOUSE_COLLIDER_TAG_PREFIX = "MH_"

  val TARGET_COUNTS: List<Pair<String, Int>> =
    listOf(
      "cabin" to 6,
      "farmhouse" to 4,
      "townhouse" to 3,
      "apartment" to 2,
    )

  data class OpeningSpec(
    val kind: String, // "door" | "window"
    val t: Float,
    val w: Float,
    val h: Float,
    val sill: Float,
  )

  private fun door(t: Float, w: Float = 1.1f, h: Float = 2.2f) =
    OpeningSpec(kind = "door", t = t, w = w, h = h, sill = 0f)

  private fun win(t: Float, w: Float = 1.4f, h: Float = 1.2f, sill: Float = 1.0f) =
    OpeningSpec(kind = "window", t = t, w = w, h = h, sill = sill)

  data class InnerWallSpec(
    val ax: Float,
    val az: Float,
    val bx: Float,
    val bz: Float,
    val open: List<OpeningSpec>,
  )

  data class OuterFloorSpec(
    val front: List<OpeningSpec> = emptyList(),
    val back: List<OpeningSpec> = emptyList(),
    val left: List<OpeningSpec> = emptyList(),
    val right: List<OpeningSpec> = emptyList(),
  )

  data class StairSpec(
    val level: Int,
    val fromX: Float,
    val fromZ: Float,
    val dir: String, // "z+" | "z-" | "x+" | "x-"
    val width: Float = 1.2f,
    val exit: String, // "x-" | "x+" | "z-" | "z+"
  )

  data class BalconySpec(
    val floor: Int,
    val x0: Float,
    val x1: Float,
    val depth: Float,
  )

  data class PropPlacement(
    val kind: String,
    val floor: Int,
    val x: Float,
    val z: Float,
    val rot: Boolean = false,
  )

  data class LootPlacement(
    val floor: Int,
    val x: Float,
    val z: Float,
    val kind: String, // "weapon" | "ammo" | "med" | "armor"
  )

  data class HousePalette(
    val wall: String,
    val inner: String,
    val floor: String,
    val roof: String,
    val stairs: String,
    val rail: String,
    val trim: String,
  )

  data class ModularHouseSpec(
    val id: String,
    val name: String,
    val width: Float,
    val depth: Float,
    val floors: Int,
    val roof: String, // "gable" | "flat"
    val palette: HousePalette,
    val outer: Map<Int, OuterFloorSpec>,
    val inner: Map<Int, List<InnerWallSpec>>,
    val stairs: List<StairSpec>,
    val balconies: List<BalconySpec>,
    val props: List<PropPlacement>,
    val loot: List<LootPlacement>,
  )

  data class RectXZ(val x0: Float, val x1: Float, val z0: Float, val z1: Float)

  data class StairGeom(
    val rect: RectXZ,
    val axis: Char, // 'x' or 'z'
    val sign: Int,
    val w: Float,
    val length: Float,
  )

  data class HouseBox(
    val type: String, // floor, roofSlab, wall, glass, stairs, rail, parapet, prop, roofGable
    val mat: String,
    val floor: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val sx: Float,
    val sy: Float,
    val sz: Float,
    val collider: Boolean,
    val ridge: Char? = null, // 'x' or 'z' for roofGable
  )

  data class BuiltLootPoint(
    val floor: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val kind: String,
  )

  data class BuiltModularHouse(
    val id: String,
    val name: String,
    val width: Float,
    val depth: Float,
    val floors: Int,
    val height: Float,
    val palette: HousePalette,
    val boxes: List<HouseBox>,
    val loot: List<BuiltLootPoint>,
    val localDoorWaypoints: List<LocalDoorWaypoint>,
    val localStairWaypoints: List<LocalStairWaypoint>,
    val localLights: List<LocalLightPoint>,
  )

  data class LocalDoorWaypoint(
    val floor: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val approachX: Float,
    val approachZ: Float,
    val isOuter: Boolean,
  )

  data class LocalStairWaypoint(
    val fromLevel: Int,
    val toLevel: Int,
    val bottomX: Float,
    val bottomY: Float,
    val bottomZ: Float,
    val topX: Float,
    val topY: Float,
    val topZ: Float,
  )

  data class LocalLightPoint(
    val x: Float,
    val y: Float,
    val z: Float,
    val floor: Int,
  )

  data class WorldDoorWaypoint(
    val floor: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val approachX: Float,
    val approachZ: Float,
    val isOuter: Boolean,
  )

  data class WorldStairWaypoint(
    val fromLevel: Int,
    val toLevel: Int,
    val bottomX: Float,
    val bottomY: Float,
    val bottomZ: Float,
    val topX: Float,
    val topY: Float,
    val topZ: Float,
  )

  data class WorldLootPoint(
    val uid: String,
    val floor: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val rawKind: String,
    val lootKind: LootItemKind,
  )

  data class WorldLightPoint(
    val x: Float,
    val y: Float,
    val z: Float,
    val floor: Int,
  )

  data class PlacedModularHouse(
    val instanceId: String,
    val specId: String,
    val name: String,
    val centerX: Float,
    val baseY: Float,
    val centerZ: Float,
    val quarters: Int, // 0..3
    val width: Float,  // world-aligned X span after rotation
    val depth: Float,  // world-aligned Z span after rotation
    val floors: Int,
    val height: Float,
    val built: BuiltModularHouse,
    val colliders: List<AabbCollider>,
    val opaqueBoxes: List<PropBoxSpec>,
    val glassBoxes: List<PropBoxSpec>,
    val gabledRoofs: List<GabledRoofSpec>,
    val doorWaypoints: List<WorldDoorWaypoint>,
    val stairWaypoints: List<WorldStairWaypoint>,
    val lootPoints: List<WorldLootPoint>,
    val interiorLights: List<WorldLightPoint>, // <= 2 warm point lights per house
  ) {
    val halfW: Float get() = width * 0.5f
    val halfD: Float get() = depth * 0.5f
  }

  private val PROP_DIMS: Map<String, FloatArray> =
    mapOf(
      "table" to floatArrayOf(1.4f, 0.75f, 0.8f),
      "desk" to floatArrayOf(1.4f, 0.75f, 0.7f),
      "bed" to floatArrayOf(2.0f, 0.55f, 1.5f),
      "sofa" to floatArrayOf(2.0f, 0.8f, 0.9f),
      "counter" to floatArrayOf(2.4f, 0.95f, 0.6f),
      "wardrobe" to floatArrayOf(1.0f, 2.0f, 0.6f),
      "shelf" to floatArrayOf(1.2f, 1.9f, 0.35f),
      "crate" to floatArrayOf(0.9f, 0.9f, 0.9f),
      "barrel" to floatArrayOf(0.7f, 1.0f, 0.7f),
    )

  private val PROP_MATS: Map<String, String> =
    mapOf(
      "table" to "wood",
      "desk" to "wood",
      "bed" to "fabric",
      "sofa" to "fabric",
      "counter" to "metal",
      "wardrobe" to "wood",
      "shelf" to "wood",
      "crate" to "crate",
      "barrel" to "metal",
    )

  private val DEFAULT_MAT_HEX: Map<String, String> =
    mapOf(
      "glass" to "#7fd8ff",
      "wood" to "#7b5a3a",
      "fabric" to "#4b5d73",
      "metal" to "#59626b",
      "crate" to "#8a6a3b",
    )

  val HOUSES: Map<String, ModularHouseSpec> =
    mapOf(
      "cabin" to
        ModularHouseSpec(
          id = "cabin",
          name = "Cabin",
          width = 8f,
          depth = 6f,
          floors = 1,
          roof = "gable",
          palette =
            HousePalette(
              wall = "#a9794c",
              inner = "#d8c7a8",
              floor = "#7a5a3c",
              roof = "#5b3a2a",
              stairs = "#6b4f3a",
              rail = "#2f3a48",
              trim = "#8c6239",
            ),
          outer =
            mapOf(
              0 to
                OuterFloorSpec(
                  front = listOf(door(2.2f), win(5.8f)),
                  back = listOf(win(2.2f), win(5.8f)),
                  left = listOf(win(3f)),
                  right = listOf(win(3f)),
                )
            ),
          inner =
            mapOf(
              0 to listOf(InnerWallSpec(1f, -3f, 1f, 3f, listOf(door(3f, 1.0f))))
            ),
          stairs = emptyList(),
          balconies = emptyList(),
          props =
            listOf(
              PropPlacement("table", 0, -1.2f, -1.3f),
              PropPlacement("sofa", 0, -3.4f, -0.6f, rot = true),
              PropPlacement("counter", 0, -2.6f, -2.6f),
              PropPlacement("bed", 0, 2.85f, -2.0f),
              PropPlacement("wardrobe", 0, 3.3f, 2.4f),
              PropPlacement("crate", 0, -3.2f, 2.3f),
            ),
          loot =
            listOf(
              LootPlacement(0, -1.2f, -0.2f, "weapon"),
              LootPlacement(0, 2.8f, 0.6f, "ammo"),
            ),
        ),
      "farmhouse" to
        ModularHouseSpec(
          id = "farmhouse",
          name = "Farmhouse",
          width = 12f,
          depth = 8f,
          floors = 1,
          roof = "gable",
          palette =
            HousePalette(
              wall = "#e6dccb",
              inner = "#f0eadf",
              floor = "#9a7a55",
              roof = "#a8412f",
              stairs = "#6b4f3a",
              rail = "#2f3a48",
              trim = "#b9a98e",
            ),
          outer =
            mapOf(
              0 to
                OuterFloorSpec(
                  front = listOf(door(2.5f), win(7f), win(10.2f)),
                  back = listOf(win(2.5f), win(6f), door(9f)),
                  left = listOf(win(2f), win(6f)),
                  right = listOf(win(2f), win(6f)),
                )
            ),
          inner =
            mapOf(
              0 to
                listOf(
                  InnerWallSpec(-1f, -4f, -1f, 4f, listOf(door(2f, 1.0f), door(6f, 1.0f))),
                  InnerWallSpec(-1f, 0f, 6f, 0f, listOf(door(4f, 1.0f))),
                )
            ),
          stairs = emptyList(),
          balconies = emptyList(),
          props =
            listOf(
              PropPlacement("sofa", 0, -5.4f, 0.9f, rot = true),
              PropPlacement("table", 0, -3.2f, -2.4f),
              PropPlacement("shelf", 0, -5.7f, -1.0f, rot = true),
              PropPlacement("counter", 0, 3.8f, 3.5f),
              PropPlacement("table", 0, 1.8f, 1.8f),
              PropPlacement("bed", 0, 4.4f, -2.6f),
              PropPlacement("wardrobe", 0, 0.2f, -3.4f),
              PropPlacement("crate", 0, 5.2f, -0.9f),
            ),
          loot =
            listOf(
              LootPlacement(0, -3.2f, -1.0f, "weapon"),
              LootPlacement(0, 1.8f, 0.7f, "med"),
              LootPlacement(0, 4.4f, -0.8f, "ammo"),
            ),
        ),
      "townhouse" to
        ModularHouseSpec(
          id = "townhouse",
          name = "Townhouse",
          width = 10f,
          depth = 8f,
          floors = 2,
          roof = "flat",
          palette =
            HousePalette(
              wall = "#9aa4ad",
              inner = "#d9dde1",
              floor = "#6f737a",
              roof = "#4a4f57",
              stairs = "#55606b",
              rail = "#22E6FF",
              trim = "#6c7680",
            ),
          outer =
            mapOf(
              0 to
                OuterFloorSpec(
                  front = listOf(door(3.5f), win(1.5f), win(7.5f)),
                  back = listOf(win(2f), win(7f)),
                  left = listOf(win(2f), win(6f)),
                  right = listOf(win(2f), win(6f)),
                ),
              1 to
                OuterFloorSpec(
                  front = listOf(win(2f), door(7.5f, 1.2f, 2.1f)),
                  back = listOf(win(2f), win(7f)),
                  left = listOf(win(2f), win(6f)),
                  right = listOf(win(2f), win(6f)),
                ),
            ),
          inner =
            mapOf(
              0 to
                listOf(
                  InnerWallSpec(-5f, 0f, 1.4f, 0f, listOf(door(3f, 1.0f))),
                  InnerWallSpec(1.4f, -4f, 1.4f, 0f, listOf(door(2f, 1.0f))),
                ),
              1 to
                listOf(
                  InnerWallSpec(0f, -4f, 0f, 4f, listOf(door(2.2f, 1.0f), door(4.7f, 1.0f))),
                  InnerWallSpec(-5f, 0f, 0f, 0f, emptyList()),
                  InnerWallSpec(0f, 1.4f, 5f, 1.4f, listOf(door(1.5f, 1.1f))),
                ),
            ),
          stairs = listOf(StairSpec(level = 0, fromX = 4.1f, fromZ = -3.4f, dir = "z+", width = 1.2f, exit = "x-")),
          balconies = listOf(BalconySpec(floor = 1, x0 = 0.8f, x1 = 4.2f, depth = 1.4f)),
          props =
            listOf(
              PropPlacement("sofa", 0, -4.3f, 2.0f, rot = true),
              PropPlacement("table", 0, 0.3f, 1.6f),
              PropPlacement("crate", 0, 4.2f, 3.2f),
              PropPlacement("counter", 0, -2.6f, -3.4f),
              PropPlacement("table", 0, -2.8f, -1.4f),
              PropPlacement("bed", 1, -3.6f, 2.8f),
              PropPlacement("wardrobe", 1, -2.0f, 3.4f),
              PropPlacement("bed", 1, -3.6f, -2.8f),
              PropPlacement("desk", 1, 4.0f, 2.3f),
              PropPlacement("shelf", 1, 4.7f, 3.3f, rot = true),
              PropPlacement("crate", 1, 1.5f, -3.2f),
            ),
          loot =
            listOf(
              LootPlacement(0, -0.5f, -2.0f, "ammo"),
              LootPlacement(0, 2.0f, 2.2f, "med"),
              LootPlacement(1, -2.0f, 1.5f, "weapon"),
              LootPlacement(1, 2.0f, 2.2f, "armor"),
              LootPlacement(1, 1.5f, -1.8f, "ammo"),
            ),
        ),
      "apartment" to
        run {
          val sharedInner =
            listOf(
              InnerWallSpec(-1f, -5f, -1f, 5f, listOf(door(2.5f, 1.0f), door(7.5f, 1.0f))),
              InnerWallSpec(1f, -5f, 1f, 5f, listOf(door(2.5f, 1.0f), door(7.5f, 1.0f))),
              InnerWallSpec(-6f, 0f, -1f, 0f, emptyList()),
              InnerWallSpec(1f, 0f, 6f, 0f, emptyList()),
            )
          ModularHouseSpec(
            id = "apartment",
            name = "Apartment Block",
            width = 12f,
            depth = 10f,
            floors = 3,
            roof = "flat",
            palette =
              HousePalette(
                wall = "#7f8b99",
                inner = "#dfe4ea",
                floor = "#5d636c",
                roof = "#3d434b",
                stairs = "#46515d",
                rail = "#FF2E9A",
                trim = "#5c6672",
              ),
            outer =
              mapOf(
                0 to
                  OuterFloorSpec(
                    front = listOf(win(2.5f), door(6f, 1.8f, 2.3f), win(9.5f)),
                    back = listOf(win(2.5f), win(6f), win(9.5f)),
                    left = listOf(win(2.5f), win(7.5f)),
                    right = listOf(win(2.5f), win(7.5f)),
                  ),
                1 to
                  OuterFloorSpec(
                    front = listOf(win(2.5f), win(6f), win(9.5f)),
                    back = listOf(win(2.5f), win(6f), win(9.5f)),
                    left = listOf(win(2.5f), win(7.5f)),
                    right = listOf(win(2.5f), win(7.5f)),
                  ),
                2 to
                  OuterFloorSpec(
                    front = listOf(win(2.5f), win(6f), win(9.5f)),
                    back = listOf(win(2.5f), win(6f), win(9.5f)),
                    left = listOf(win(2.5f), win(7.5f)),
                    right = listOf(win(2.5f), win(7.5f)),
                  ),
              ),
            inner = mapOf(0 to sharedInner, 1 to sharedInner, 2 to sharedInner),
            stairs =
              listOf(
                StairSpec(level = 0, fromX = -5.2f, fromZ = -4.3f, dir = "z+", width = 1.2f, exit = "x+"),
                StairSpec(level = 1, fromX = 5.2f, fromZ = -4.3f, dir = "z+", width = 1.2f, exit = "x-"),
                StairSpec(level = 2, fromX = -5.2f, fromZ = -4.3f, dir = "z+", width = 1.2f, exit = "x+"),
              ),
            balconies = emptyList(),
            props =
              listOf(
                PropPlacement("sofa", 0, -3.5f, 3.2f),
                PropPlacement("table", 0, -3.5f, 1.4f),
                PropPlacement("bed", 0, 3.8f, 3.5f),
                PropPlacement("counter", 0, 3.6f, -3.0f),
                PropPlacement("bed", 1, -3.6f, 3.5f),
                PropPlacement("desk", 1, 3.6f, 2.2f),
                PropPlacement("bed", 1, -3.2f, -2.0f),
                PropPlacement("crate", 1, 3.2f, -2.0f),
                PropPlacement("sofa", 2, -3.5f, 3.2f),
                PropPlacement("wardrobe", 2, 3.4f, 3.9f),
                PropPlacement("table", 2, 3.0f, -2.0f),
                PropPlacement("crate", 2, -3.0f, -2.0f),
                PropPlacement("crate", 3, 0f, 2.0f),
                PropPlacement("barrel", 3, 4.5f, 3.5f),
                PropPlacement("crate", 3, -2.5f, -2.5f),
              ),
            loot =
              listOf(
                LootPlacement(0, -2.0f, 1.0f, "ammo"),
                LootPlacement(0, 2.0f, -1.0f, "med"),
                LootPlacement(1, 2.4f, 0.8f, "weapon"),
                LootPlacement(1, -2.0f, -1.0f, "armor"),
                LootPlacement(2, 2.0f, -1.0f, "weapon"),
                LootPlacement(2, -2.2f, 1.0f, "med"),
                LootPlacement(3, 0f, 3.6f, "weapon"),
              ),
          )
        },
    )

  private val builtHouseCache = ConcurrentHashMap<String, BuiltModularHouse>()

  fun clearCacheForTest() {
    builtHouseCache.clear()
  }

  /** Returns the cached built house geometry for a given spec id. */
  fun getBuiltHouse(specId: String): BuiltModularHouse {
    val cached = builtHouseCache[specId]
    if (cached != null) return cached
    val spec = HOUSES[specId] ?: error("Unknown modular house id: $specId")
    val built = buildHouse(spec)
    return builtHouseCache.putIfAbsent(specId, built) ?: built
  }

  fun isCached(specId: String): Boolean = builtHouseCache.containsKey(specId)

  private fun subtractRect(rects: List<RectXZ>, hole: RectXZ): List<RectXZ> {
    val out = ArrayList<RectXZ>()
    for (r in rects) {
      if (hole.x1 <= r.x0 || hole.x0 >= r.x1 || hole.z1 <= r.z0 || hole.z0 >= r.z1) {
        out.add(r)
        continue
      }
      if (hole.x0 > r.x0) out.add(RectXZ(r.x0, hole.x0, r.z0, r.z1))
      if (hole.x1 < r.x1) out.add(RectXZ(hole.x1, r.x1, r.z0, r.z1))
      val ox0 = max(r.x0, hole.x0)
      val ox1 = min(r.x1, hole.x1)
      if (hole.z0 > r.z0) out.add(RectXZ(ox0, ox1, r.z0, hole.z0))
      if (hole.z1 < r.z1) out.add(RectXZ(ox0, ox1, hole.z1, r.z1))
    }
    return out
  }

  fun stairGeometry(st: StairSpec): StairGeom {
    val len = STEPS_PER_FLIGHT * STEP_RUN
    val w = st.width
    val fx = st.fromX
    val fz = st.fromZ
    return when (st.dir) {
      "z+" -> StairGeom(RectXZ(fx - w / 2f, fx + w / 2f, fz, fz + len), 'z', 1, w, len)
      "z-" -> StairGeom(RectXZ(fx - w / 2f, fx + w / 2f, fz - len, fz), 'z', -1, w, len)
      "x+" -> StairGeom(RectXZ(fx, fx + len, fz - w / 2f, fz + w / 2f), 'x', 1, w, len)
      "x-" -> StairGeom(RectXZ(fx - len, fx, fz - w / 2f, fz + w / 2f), 'x', -1, w, len)
      else -> error("bad stair dir ${st.dir}")
    }
  }

  private fun round3(v: Float): Float = (v * 1000f).roundToInt() / 1000f

  /** Direct 1:1 port of `buildHouse(spec)` from `/houses.js`. */
  fun buildHouse(spec: ModularHouseSpec): BuiltModularHouse {
    val boxes = ArrayList<HouseBox>()
    val doorWps = ArrayList<LocalDoorWaypoint>()
    val stairWps = ArrayList<LocalStairWaypoint>()
    val w = spec.width
    val d = spec.depth
    val n = spec.floors

    fun box(
      type: String,
      mat: String,
      floor: Int,
      cx: Float,
      cy: Float,
      cz: Float,
      sx: Float,
      sy: Float,
      sz: Float,
      collider: Boolean = true,
    ) {
      boxes.add(
        HouseBox(
          type = type,
          mat = mat,
          floor = floor,
          x = round3(cx),
          y = round3(cy),
          z = round3(cz),
          sx = round3(sx),
          sy = round3(sy),
          sz = round3(sz),
          collider = collider,
        )
      )
    }

    fun wall(
      axis: Char,
      fixed: Float,
      from: Float,
      to: Float,
      base: Float,
      y0: Float,
      h: Float,
      t: Float,
      openings: List<OpeningSpec>,
      mat: String,
      floor: Int,
      isOuter: Boolean,
      outerSign: Float,
    ) {
      fun piece(
        a: Float,
        b: Float,
        ya: Float,
        yb: Float,
        type: String,
        m: String,
        collider: Boolean = true,
        thick: Float = t,
      ) {
        if (b - a < 0.01f || yb - ya < 0.01f) return
        val c = (a + b) / 2f
        val len = b - a
        val cy = (ya + yb) / 2f
        val sy = yb - ya
        if (axis == 'x') box(type, m, floor, c, cy, fixed, len, sy, thick, collider)
        else box(type, m, floor, fixed, cy, c, thick, sy, len, collider)
      }

      val ops = openings.sortedBy { base + it.t }
      var cur = from
      for (o in ops) {
        val oc = base + o.t
        val lo = max(from, oc - o.w / 2f)
        val hi = min(to, oc + o.w / 2f)
        piece(cur, lo, y0, y0 + h, "wall", mat)
        if (o.sill > 0f) piece(lo, hi, y0, y0 + o.sill, "wall", mat)
        piece(lo, hi, y0 + o.sill + o.h, y0 + h, "wall", mat)
        if (o.kind == "window") {
          piece(lo, hi, y0 + o.sill, y0 + o.sill + o.h, "glass", "glass", collider = false, thick = 0.04f)
        } else if (o.kind == "door") {
          val dc = (lo + hi) * 0.5f
          if (axis == 'x') {
            doorWps.add(
              LocalDoorWaypoint(
                floor = floor,
                x = round3(dc),
                y = round3(y0),
                z = round3(fixed),
                approachX = round3(dc),
                approachZ = round3(fixed + outerSign * (if (isOuter) 1.55f else 0.9f)),
                isOuter = isOuter,
              )
            )
          } else {
            doorWps.add(
              LocalDoorWaypoint(
                floor = floor,
                x = round3(fixed),
                y = round3(y0),
                z = round3(dc),
                approachX = round3(fixed + outerSign * (if (isOuter) 1.55f else 0.9f)),
                approachZ = round3(dc),
                isOuter = isOuter,
              )
            )
          }
        }
        cur = hi
      }
      piece(cur, to, y0, y0 + h, "wall", mat)
    }

    // floors / ceilings (slabs with stair holes)
    for (lvl in 0..n) {
      var rects = listOf(RectXZ(-w / 2f, w / 2f, -d / 2f, d / 2f))
      for (st in spec.stairs) {
        if (st.level + 1 == lvl) {
          rects = subtractRect(rects, stairGeometry(st).rect)
        }
      }
      for (r in rects) {
        val y = lvl * FLOOR_H
        box(
          type = if (lvl < n) "floor" else "roofSlab",
          mat = if (lvl < n) "floor" else "roof",
          floor = min(lvl, n - 1),
          cx = (r.x0 + r.x1) / 2f,
          cy = y - SLAB_T / 2f,
          cz = (r.z0 + r.z1) / 2f,
          sx = r.x1 - r.x0,
          sy = SLAB_T,
          sz = r.z1 - r.z0,
        )
      }
    }

    // walls
    for (f in 0 until n) {
      val y0 = f * FLOOR_H
      val o = spec.outer[f] ?: OuterFloorSpec()
      wall('x', d / 2f - WALL_T / 2f, -w / 2f, w / 2f, -w / 2f, y0, FLOOR_H, WALL_T, o.front, "wall", f, true, 1f)
      wall('x', -d / 2f + WALL_T / 2f, -w / 2f, w / 2f, -w / 2f, y0, FLOOR_H, WALL_T, o.back, "wall", f, true, -1f)
      wall('z', -w / 2f + WALL_T / 2f, -d / 2f + WALL_T, d / 2f - WALL_T, -d / 2f, y0, FLOOR_H, WALL_T, o.left, "wall", f, true, -1f)
      wall('z', w / 2f - WALL_T / 2f, -d / 2f + WALL_T, d / 2f - WALL_T, -d / 2f, y0, FLOOR_H, WALL_T, o.right, "wall", f, true, 1f)
      for (iw in spec.inner[f].orEmpty()) {
        if (iw.ax == iw.bx) {
          val lo = min(iw.az, iw.bz)
          val hi = max(iw.az, iw.bz)
          wall('z', iw.ax, lo, hi, lo, y0, FLOOR_H, INNER_T, iw.open, "inner", f, false, 1f)
        } else {
          val lo = min(iw.ax, iw.bx)
          val hi = max(iw.ax, iw.bx)
          wall('x', iw.az, lo, hi, lo, y0, FLOOR_H, INNER_T, iw.open, "inner", f, false, 1f)
        }
      }
    }

    // stairs + hole railings
    fun rail(floor: Int, cx: Float, cz: Float, sx: Float, sz: Float, y: Float) =
      box("rail", "rail", floor, cx, y + RAIL_H / 2f, cz, sx, RAIL_H, sz)

    for (st in spec.stairs) {
      val g = stairGeometry(st)
      val y0 = st.level * FLOOR_H
      val fx = st.fromX
      val fz = st.fromZ
      for (i in 0 until STEPS_PER_FLIGHT) {
        val top = y0 + (i + 1) * STEP_RISE
        val along = (if (g.axis == 'z') fz else fx) + g.sign * (i + 0.5f) * STEP_RUN
        if (g.axis == 'z') box("stairs", "stairs", st.level, fx, (y0 + top) / 2f, along, g.w, top - y0, STEP_RUN)
        else box("stairs", "stairs", st.level, along, (y0 + top) / 2f, fz, STEP_RUN, top - y0, g.w)
      }
      val top = (st.level + 1) * FLOOR_H
      val r = g.rect
      val t = 0.06f
      val topEnd = st.dir
      val edges: Map<String, () -> Unit> =
        mapOf(
          "x-" to { rail(st.level + 1, r.x0 - t / 2f, (r.z0 + r.z1) / 2f, t, r.z1 - r.z0, top) },
          "x+" to { rail(st.level + 1, r.x1 + t / 2f, (r.z0 + r.z1) / 2f, t, r.z1 - r.z0, top) },
          "z-" to { rail(st.level + 1, (r.x0 + r.x1) / 2f, r.z0 - t / 2f, r.x1 - r.x0, t, top) },
          "z+" to { rail(st.level + 1, (r.x0 + r.x1) / 2f, r.z1 + t / 2f, r.x1 - r.x0, t, top) },
        )
      for ((e, drawRail) in edges) {
        if (e != st.exit && e != topEnd) drawRail()
      }

      // Bot waypoints at bottom and top of every staircase
      val botX: Float
      val botZ: Float
      val topX: Float
      val topZ: Float
      if (g.axis == 'z') {
        botX = fx
        botZ = fz - g.sign * 0.55f
        val endZ = fz + g.sign * g.length
        topX =
          when (st.exit) {
            "x+" -> r.x1 + 0.65f
            "x-" -> r.x0 - 0.65f
            else -> fx
          }
        topZ = endZ - g.sign * 0.55f
      } else {
        botX = fx - g.sign * 0.55f
        botZ = fz
        val endX = fx + g.sign * g.length
        topX = endX - g.sign * 0.55f
        topZ =
          when (st.exit) {
            "z+" -> r.z1 + 0.65f
            "z-" -> r.z0 - 0.65f
            else -> fz
          }
      }
      stairWps.add(
        LocalStairWaypoint(
          fromLevel = st.level,
          toLevel = st.level + 1,
          bottomX = round3(botX),
          bottomY = round3(y0),
          bottomZ = round3(botZ),
          topX = round3(topX),
          topY = round3(top),
          topZ = round3(topZ),
        )
      )
    }

    // balconies
    for (b in spec.balconies) {
      val y = b.floor * FLOOR_H
      val z0 = d / 2f
      val z1 = d / 2f + b.depth
      val t = 0.08f
      box("floor", "floor", b.floor, (b.x0 + b.x1) / 2f, y - SLAB_T / 2f, (z0 + z1) / 2f - WALL_T / 2f, b.x1 - b.x0, SLAB_T, b.depth + WALL_T)
      box("rail", "rail", b.floor, (b.x0 + b.x1) / 2f, y + RAIL_H / 2f, z1 - t / 2f, b.x1 - b.x0, RAIL_H, t)
      box("rail", "rail", b.floor, b.x0 + t / 2f, y + RAIL_H / 2f, (z0 + z1) / 2f, t, RAIL_H, b.depth)
      box("rail", "rail", b.floor, b.x1 - t / 2f, y + RAIL_H / 2f, (z0 + z1) / 2f, t, RAIL_H, b.depth)
    }

    // roof
    val top = n * FLOOR_H
    if (spec.roof == "gable") {
      boxes.add(
        HouseBox(
          type = "roofGable",
          mat = "roof",
          floor = n,
          x = 0f,
          y = top,
          z = 0f,
          sx = w + 0.8f,
          sy = min(w, d) * 0.32f,
          sz = d + 0.8f,
          collider = false,
          ridge = if (w >= d) 'x' else 'z',
        )
      )
    } else {
      val pt = WALL_T
      box("parapet", "trim", n, 0f, top + PARAPET_H / 2f, d / 2f - pt / 2f, w, PARAPET_H, pt)
      box("parapet", "trim", n, 0f, top + PARAPET_H / 2f, -d / 2f + pt / 2f, w, PARAPET_H, pt)
      box("parapet", "trim", n, -w / 2f + pt / 2f, top + PARAPET_H / 2f, 0f, pt, PARAPET_H, d - 2f * pt)
      box("parapet", "trim", n, w / 2f - pt / 2f, top + PARAPET_H / 2f, 0f, pt, PARAPET_H, d - 2f * pt)
    }

    // props
    for (p in spec.props) {
      val dims = PROP_DIMS[p.kind] ?: error("Unknown prop kind: ${p.kind}")
      val mat = PROP_MATS[p.kind] ?: "wood"
      val sx = dims[0]
      val sy = dims[1]
      val sz = dims[2]
      val ax = if (p.rot) sz else sx
      val az = if (p.rot) sx else sz
      val y = p.floor * FLOOR_H
      box("prop", mat, min(p.floor, n - 1), p.x, y + sy / 2f, p.z, ax, sy, az)
    }

    val loot = spec.loot.map { BuiltLootPoint(it.floor, it.x, it.floor * FLOOR_H + 0.1f, it.z, it.kind) }

    // At most 2 soft warm interior point lights per house (no shadows).
    val lights =
      when {
        n >= 3 ->
          listOf(
            LocalLightPoint(0f, 0f * FLOOR_H + 2.55f, 0f, 0),
            LocalLightPoint(0f, 1f * FLOOR_H + 2.55f, 0f, 1),
          )
        n == 2 ->
          listOf(
            LocalLightPoint(-1.2f, 0f * FLOOR_H + 2.55f, 0.2f, 0),
            LocalLightPoint(-1.2f, 1f * FLOOR_H + 2.55f, 0.2f, 1),
          )
        w >= 11f ->
          listOf(
            LocalLightPoint(-3.0f, 2.55f, 0f, 0),
            LocalLightPoint(2.5f, 2.55f, 0f, 0),
          )
        else ->
          listOf(
            LocalLightPoint(-1.0f, 2.55f, 0f, 0),
          )
      }.take(MAX_LIGHTS_PER_HOUSE)

    return BuiltModularHouse(
      id = spec.id,
      name = spec.name,
      width = w,
      depth = d,
      floors = n,
      height = top + (if (spec.roof == "gable") min(w, d) * 0.32f else PARAPET_H),
      palette = spec.palette,
      boxes = boxes,
      loot = loot,
      localDoorWaypoints = doorWps,
      localStairWaypoints = stairWps,
      localLights = lights,
    )
  }

  /**
   * Exact quarter-turn rotation rule from `/houses.js`:
   * For each quarter turn: `(x, z) = (-z, x)` and `(sx, sz) = (sz, sx)`.
   */
  fun rotateXZ(lx: Float, lz: Float, quarters: Int): Pair<Float, Float> {
    var x = lx
    var z = lz
    val q = ((quarters % 4) + 4) % 4
    repeat(q) {
      val nx = -z
      val nz = x
      x = nx
      z = nz
    }
    return Pair(x, z)
  }

  fun rotateSizeXZ(lsx: Float, lsz: Float, quarters: Int): Pair<Float, Float> {
    var sx = lsx
    var sz = lsz
    val q = ((quarters % 4) + 4) % 4
    repeat(q) {
      val nsx = sz
      val nsz = sx
      sx = nsx
      sz = nsz
    }
    return Pair(sx, sz)
  }

  /** Direct 1:1 port of `worldColliders(built, px, pz, quarters, py)` from `/houses.js`. */
  fun worldColliders(
    built: BuiltModularHouse,
    px: Float,
    pz: Float,
    quarters: Int = 0,
    py: Float = 0f,
    instanceTag: String = "",
  ): List<AabbCollider> {
    val out = ArrayList<AabbCollider>(built.boxes.size)
    val q = ((quarters % 4) + 4) % 4
    for (b in built.boxes) {
      if (!b.collider) continue
      val (rx, rz) = rotateXZ(b.x, b.z, q)
      val (rsx, rsz) = rotateSizeXZ(b.sx, b.sz, q)
      out.add(
        AabbCollider(
          minX = px + rx - rsx * 0.5f,
          maxX = px + rx + rsx * 0.5f,
          minY = py + b.y - b.sy * 0.5f,
          maxY = py + b.y + b.sy * 0.5f,
          minZ = pz + rz - rsz * 0.5f,
          maxZ = pz + rz + rsz * 0.5f,
          tag = "${HOUSE_COLLIDER_TAG_PREFIX}${instanceTag}_${b.type}",
        )
      )
    }
    return out
  }

  private fun hexToRgb(hex: String): FloatArray {
    val clean = hex.removePrefix("#")
    val v = clean.toLong(16).toInt()
    return floatArrayOf(
      ((v shr 16) and 0xFF) / 255f,
      ((v shr 8) and 0xFF) / 255f,
      (v and 0xFF) / 255f,
    )
  }

  private fun matColor(palette: HousePalette, mat: String): FloatArray {
    val hex =
      when (mat) {
        "wall" -> palette.wall
        "inner" -> palette.inner
        "floor" -> palette.floor
        "roof" -> palette.roof
        "stairs" -> palette.stairs
        "rail" -> palette.rail
        "trim" -> palette.trim
        else -> DEFAULT_MAT_HEX[mat] ?: "#999999"
      }
    return hexToRgb(hex)
  }

  private fun matSurface(mat: String): MaterialSurface =
    when (mat) {
      "glass" -> MaterialSurface.GLASS
      "floor", "roof", "trim" -> MaterialSurface.SLATE
      "rail", "metal" -> MaterialSurface.CAR_PAINT
      "stairs", "wood", "crate" -> MaterialSurface.WOOD
      "fabric" -> MaterialSurface.CLOTH
      else -> MaterialSurface.STUCCO
    }

  private fun distToSegment(
    px: Float,
    pz: Float,
    x1: Float,
    z1: Float,
    x2: Float,
    z2: Float,
  ): Triple<Float, Float, Float> {
    val dx = x2 - x1
    val dz = z2 - z1
    val lenSq = dx * dx + dz * dz
    if (lenSq < 1e-4f) {
      return Triple(hypot(px - x1, pz - z1), x1, z1)
    }
    val t = (((px - x1) * dx + (pz - z1) * dz) / lenSq).coerceIn(0f, 1f)
    val cx = x1 + t * dx
    val cz = z1 + t * dz
    return Triple(hypot(px - cx, pz - cz), cx, cz)
  }

  private fun nearestRoadInfo(
    x: Float,
    z: Float,
    roads: List<TerrainHeightfield.RoadSeg>,
  ): Triple<Float, Float, Float> {
    var bestDist = Float.MAX_VALUE
    var bestDirX = 0f
    var bestDirZ = 1f
    for (seg in roads) {
      val (rawDist, cx, cz) = distToSegment(x, z, seg.x1, seg.z1, seg.x2, seg.z2)
      val edgeDist = rawDist - seg.halfWidth
      if (edgeDist < bestDist) {
        bestDist = edgeDist
        val vx = cx - x
        val vz = cz - z
        val len = hypot(vx, vz).coerceAtLeast(1e-4f)
        bestDirX = vx / len
        bestDirZ = vz / len
      }
    }
    return Triple(bestDist, bestDirX, bestDirZ)
  }

  /**
   * Picks the quarter-turn rotation `0..3` whose front (+Z local rotated by `q`)
   * aligns most closely with the vector `(toRoadX, toRoadZ)`.
   */
  fun quarterTurnFacing(toRoadX: Float, toRoadZ: Float): Int {
    var bestQ = 0
    var bestDot = -Float.MAX_VALUE
    for (q in 0..3) {
      val (fx, fz) = rotateXZ(0f, 1f, q)
      val dot = fx * toRoadX + fz * toRoadZ
      if (dot > bestDot) {
        bestDot = dot
        bestQ = q
      }
    }
    return bestQ
  }

  private fun terrainFlatnessSpread(
    cx: Float,
    cz: Float,
    halfW: Float,
    halfD: Float,
    mapId: GameMapId,
  ): Pair<Float, Float> {
    var minY = Float.MAX_VALUE
    var maxY = -Float.MAX_VALUE
    var sumY = 0f
    var count = 0
    val xs = floatArrayOf(cx - halfW, cx, cx + halfW)
    val zs = floatArrayOf(cz - halfD, cz, cz + halfD)
    for (sx in xs) {
      for (sz in zs) {
        val h = TerrainHeightfield.elevationAt(sx, sz, mapId)
        minY = min(minY, h)
        maxY = max(maxY, h)
        sumY += h
        count++
      }
    }
    return Pair(maxY - minY, sumY / count)
  }

  private fun isFootprintOnLand(
    cx: Float,
    cz: Float,
    halfW: Float,
    halfD: Float,
    mapId: GameMapId,
  ): Boolean {
    val margin = 3.2f
    val pts =
      arrayOf(
        cx to cz,
        (cx - halfW - margin) to (cz - halfD - margin),
        (cx + halfW + margin) to (cz - halfD - margin),
        (cx - halfW - margin) to (cz + halfD + margin),
        (cx + halfW + margin) to (cz + halfD + margin),
      )
    for ((px, pz) in pts) {
      if (TerrainHeightfield.signedCoastDistance(px, pz, mapId) >= -1.5f) return false
      if (TerrainHeightfield.elevationAt(px, pz, mapId) < 0.05f) return false
    }
    return true
  }

  private fun footprintOverlapsRect(
    cx: Float,
    cz: Float,
    hw: Float,
    hd: Float,
    ox: Float,
    oz: Float,
    ohw: Float,
    ohd: Float,
    gap: Float,
  ): Boolean {
    return abs(cx - ox) < (hw + ohw + gap) && abs(cz - oz) < (hd + ohd + gap)
  }

  private val weaponLootCycle =
    listOf(
      LootItemKind.GUN_AK47,
      LootItemKind.GUN_MP5,
      LootItemKind.GUN_HK_G3,
      LootItemKind.GUN_M60,
      LootItemKind.GUN_MP40,
      LootItemKind.GUN_PP19_BIZON,
      LootItemKind.GUN_TOMMY_GUN,
      LootItemKind.GUN_RPK_16,
    )

  private val armorLootCycle =
    listOf(
      LootItemKind.VEST_LV3,
      LootItemKind.HELMET_LV3,
      LootItemKind.VEST_LV4,
      LootItemKind.HELMET_LV4,
    )

  private fun mapLootKind(rawKind: String, seq: Int): LootItemKind =
    when (rawKind) {
      "weapon" -> weaponLootCycle[seq % weaponLootCycle.size]
      "ammo" -> LootItemKind.AMMO_PACK
      "med" -> LootItemKind.MEDKIT
      "armor" -> armorLootCycle[seq % armorLootCycle.size]
      else -> LootItemKind.AMMO_PACK
    }

  private fun instantiatePlacedHouse(
    instanceId: String,
    built: BuiltModularHouse,
    px: Float,
    py: Float,
    pz: Float,
    quarters: Int,
    lootSeqStart: Int,
    displayNameOverride: String? = null,
  ): PlacedModularHouse {
    val q = ((quarters % 4) + 4) % 4
    val (worldW, worldD) = rotateSizeXZ(built.width, built.depth, q)
    val colliders = worldColliders(built, px, pz, q, py, instanceId)

    val opaqueBoxes = ArrayList<PropBoxSpec>()
    val glassBoxes = ArrayList<PropBoxSpec>()
    val gabledRoofs = ArrayList<GabledRoofSpec>()

    val innerMinX = -built.width * 0.5f + WALL_T + 0.008f
    val innerMaxX = built.width * 0.5f - WALL_T - 0.008f
    val innerMinZ = -built.depth * 0.5f + WALL_T + 0.008f
    val innerMaxZ = built.depth * 0.5f - WALL_T - 0.008f

    for (b in built.boxes) {
      val color = matColor(built.palette, b.mat)
      if (b.type == "roofGable") {
        val (rx, rz) = rotateXZ(b.x, b.z, q)
        val (rsx, rsz) = rotateSizeXZ(b.sx, b.sz, q)
        // createGabledRoofMesh() has ridge along local Z (spans X in [-0.5, 0.5], Y in [0, 1], Z in [-0.5, 0.5]).
        val localAlongX = (b.ridge == 'x')
        val rotatedAlongX = if (q % 2 == 0) localAlongX else !localAlongX
        val meshW = if (rotatedAlongX) rsz else rsx
        val meshLen = if (rotatedAlongX) rsx else rsz
        val meshYaw = if (rotatedAlongX) 90f else 0f
        gabledRoofs.add(
          GabledRoofSpec(
            cx = px + rx,
            cy = py + b.y + 0.045f,
            cz = pz + rz,
            width = meshW,
            height = b.sy,
            length = meshLen,
            yawDeg = meshYaw,
            color = color,
            surface = MaterialSurface.WOOD,
          )
        )
      } else if (b.type == "glass") {
        val (rx, rz) = rotateXZ(b.x, b.z, q)
        val (rsx, rsz) = rotateSizeXZ(b.sx, b.sz, q)
        glassBoxes.add(
          PropBoxSpec(
            cx = px + rx,
            cy = py + b.y,
            cz = pz + rz,
            sx = rsx,
            sy = b.sy,
            sz = rsz,
            color = color,
            surface = MaterialSurface.GLASS,
            roughness = 0.1f,
            metallic = 0.15f,
            castShadow = false,
          )
        )
      } else {
        // Apply tiny visual-only offsets to eliminate coplanar z-fighting while keeping colliders exact.
        var lx = b.x
        var ly = b.y
        var lz = b.z
        var lsx = b.sx
        var lsy = b.sy
        var lsz = b.sz

        when (b.type) {
          "floor", "roofSlab" -> {
            var x0 = lx - lsx * 0.5f
            var x1 = lx + lsx * 0.5f
            var z0 = lz - lsz * 0.5f
            var z1 = lz + lsz * 0.5f
            // Inset only outer perimeter edges so floor slabs never z-fight with outer walls,
            // while adjacent stair-hole slab pieces stay seamlessly joined.
            if (abs(x0 + built.width * 0.5f) < 0.02f) x0 += 0.018f
            if (abs(x1 - built.width * 0.5f) < 0.02f) x1 -= 0.018f
            if (abs(z0 + built.depth * 0.5f) < 0.02f) z0 += 0.018f
            if (abs(z1 - built.depth * 0.5f) < 0.02f) z1 -= 0.018f
            if (x1 - x0 > 0.05f) {
              lx = (x0 + x1) * 0.5f
              lsx = x1 - x0
            }
            if (z1 - z0 > 0.05f) {
              lz = (z0 + z1) * 0.5f
              lsz = z1 - z0
            }
            ly -= 0.005f
            lsy = (lsy - 0.010f).coerceAtLeast(0.02f)
          }
          "wall" -> {
            // Slight vertical clearance prevents coplanar seams with floor/roof slabs
            lsy = (lsy - 0.008f).coerceAtLeast(0.02f)
            if (b.mat == "inner") {
              // Clamp inner partition walls strictly inside outer walls to stop exterior seam bleed & interior z-fighting
              val x0 = max(lx - lsx * 0.5f, innerMinX)
              val x1 = min(lx + lsx * 0.5f, innerMaxX)
              val z0 = max(lz - lsz * 0.5f, innerMinZ)
              val z1 = min(lz + lsz * 0.5f, innerMaxZ)
              if (x1 - x0 < 0.02f || z1 - z0 < 0.02f) continue
              lx = (x0 + x1) * 0.5f
              lsx = x1 - x0
              lz = (z0 + z1) * 0.5f
              lsz = z1 - z0
              // Pull perpendicular inner-wall junctions slightly apart along the thin axis
              if (lsx > lsz) {
                lsz = (lsz - 0.008f).coerceAtLeast(0.04f)
              } else {
                lsx = (lsx - 0.008f).coerceAtLeast(0.04f)
              }
            }
            // Narrow window/door sills and headers slightly so they never shimmer against adjacent piers
            if (b.sy < FLOOR_H - 0.1f) {
              if (lsx >= lsz) {
                lsz = (lsz - 0.012f).coerceAtLeast(0.04f)
              } else {
                lsx = (lsx - 0.012f).coerceAtLeast(0.04f)
              }
            }
          }
          "parapet" -> {
            ly += 0.012f
            if (lsx >= lsz) {
              lsx = (lsx - 0.024f).coerceAtLeast(0.05f)
              lsz = (lsz - 0.008f).coerceAtLeast(0.04f)
            } else {
              lsz = (lsz - 0.024f).coerceAtLeast(0.05f)
              lsx = (lsx - 0.008f).coerceAtLeast(0.04f)
            }
          }
          "stairs" -> {
            ly += 0.004f
            lsy = (lsy - 0.008f).coerceAtLeast(0.02f)
            lsx = (lsx - 0.006f).coerceAtLeast(0.04f)
            lsz = (lsz - 0.006f).coerceAtLeast(0.04f)
          }
          "rail" -> {
            ly += 0.008f
            if (lsx >= lsz) {
              lsx = (lsx - 0.016f).coerceAtLeast(0.04f)
              lsz = (lsz - 0.006f).coerceAtLeast(0.03f)
            } else {
              lsz = (lsz - 0.016f).coerceAtLeast(0.04f)
              lsx = (lsx - 0.006f).coerceAtLeast(0.03f)
            }
          }
          "prop" -> {
            ly += 0.008f
          }
        }

        val (rx, rz) = rotateXZ(lx, lz, q)
        val (rsx, rsz) = rotateSizeXZ(lsx, lsz, q)
        opaqueBoxes.add(
          PropBoxSpec(
            cx = px + rx,
            cy = py + ly,
            cz = pz + rz,
            sx = rsx,
            sy = lsy,
            sz = rsz,
            color = color,
            surface = matSurface(b.mat),
            roughness = if (b.mat == "rail" || b.mat == "metal") 0.45f else 0.85f,
            metallic = if (b.mat == "metal" || b.mat == "rail") 0.35f else 0.0f,
            castShadow = true,
          )
        )
      }
    }

    val doorWps =
      built.localDoorWaypoints.map { wp ->
        val (rx, rz) = rotateXZ(wp.x, wp.z, q)
        val (ax, az) = rotateXZ(wp.approachX, wp.approachZ, q)
        WorldDoorWaypoint(
          floor = wp.floor,
          x = px + rx,
          y = py + wp.y,
          z = pz + rz,
          approachX = px + ax,
          approachZ = pz + az,
          isOuter = wp.isOuter,
        )
      }

    val stairWps =
      built.localStairWaypoints.map { sw ->
        val (bx, bz) = rotateXZ(sw.bottomX, sw.bottomZ, q)
        val (tx, tz) = rotateXZ(sw.topX, sw.topZ, q)
        WorldStairWaypoint(
          fromLevel = sw.fromLevel,
          toLevel = sw.toLevel,
          bottomX = px + bx,
          bottomY = py + sw.bottomY,
          bottomZ = pz + bz,
          topX = px + tx,
          topY = py + sw.topY,
          topZ = pz + tz,
        )
      }

    val lootPoints =
      built.loot.mapIndexed { i, lp ->
        val (rx, rz) = rotateXZ(lp.x, lp.z, q)
        WorldLootPoint(
          uid = "${instanceId}_loot_$i",
          floor = lp.floor,
          x = px + rx,
          y = py + lp.y,
          z = pz + rz,
          rawKind = lp.kind,
          lootKind = mapLootKind(lp.kind, lootSeqStart + i),
        )
      }

    val lights =
      built.localLights.take(MAX_LIGHTS_PER_HOUSE).map { lp ->
        val (rx, rz) = rotateXZ(lp.x, lp.z, q)
        WorldLightPoint(
          x = px + rx,
          y = py + lp.y,
          z = pz + rz,
          floor = lp.floor,
        )
      }

    return PlacedModularHouse(
      instanceId = instanceId,
      specId = built.id,
      name = displayNameOverride ?: built.name,
      centerX = px,
      baseY = py,
      centerZ = pz,
      quarters = q,
      width = worldW,
      depth = worldD,
      floors = built.floors,
      height = built.height,
      built = built,
      colliders = colliders,
      opaqueBoxes = opaqueBoxes,
      glassBoxes = glassBoxes,
      gabledRoofs = gabledRoofs,
      doorWaypoints = doorWps,
      stairWaypoints = stairWps,
      lootPoints = lootPoints,
      interiorLights = lights,
    )
  }

  /**
   * Deterministic placement planner placing exactly:
   * 6 cabins, 4 farmhouses, 3 townhouses, and 2 apartment blocks (15 total).
   *
   * Rules enforced:
   * - On flat land (not in water, not on roads)
   * - At least 12 m apart from every other modular house
   * - Clear of existing houses, GLB buildings, landmarks, and spawn plaza
   * - Front door (+Z rotated by quarter turn) faces the nearest road
   * - Terrain flattening pads registered with [TerrainHeightfield]
   */
  fun placeHousesForWorld(
    world: WorldData,
    mapId: GameMapId,
    seed: Int = 4207,
  ): List<PlacedModularHouse> {
    // Clear previous modular house pads for this map before sampling natural terrain flatness
    TerrainHeightfield.setModularHousePads(mapId, emptyList())

    val roads =
      when (mapId) {
        GameMapId.INDIA -> TerrainHeightfield.indiaRoadSegments
        GameMapId.NEXTERA -> TerrainHeightfield.nexteraRoadSegments
      }

    // Build ordered queue of 15 houses (largest first so apartment blocks & townhouses always get great flat lots)
    val queue = ArrayList<String>(15)
    repeat(2) { queue.add("apartment") }
    repeat(3) { queue.add("townhouse") }
    repeat(4) { queue.add("farmhouse") }
    repeat(6) { queue.add("cabin") }

    // Reset previously leveled pads before re-sampling so placement is deterministic
    TerrainHeightfield.setModularHousePads(mapId, emptyList())

    // Pre-collect existing obstacles to avoid overlaps
    val existingRects = ArrayList<FloatArray>() // cx, cz, halfW, halfD
    for (h in world.houses) {
      existingRects.add(floatArrayOf(h.centerX, h.centerZ, h.width * 0.5f + 4f, h.depth * 0.5f + 4f))
    }
    for (b in world.glbBuildings) {
      val half = b.targetMaxHorizontalMeters * 0.55f + 3f
      existingRects.add(floatArrayOf(b.x, b.z, half, half))
    }
    // Keep spawn/lobby/gunshop/police/market clear
    existingRects.add(floatArrayOf(world.playerSpawnX, world.playerSpawnZ, 16f, 16f))
    existingRects.add(floatArrayOf(world.gunShopCenter.first, world.gunShopCenter.second, 12f, 12f))
    existingRects.add(floatArrayOf(world.policeStationCenter.first, world.policeStationCenter.second, 24f, 20f))
    existingRects.add(floatArrayOf(world.marketCenter.first, world.marketCenter.second, 16f, 16f))
    if (mapId == GameMapId.NEXTERA) {
      // Keep Metro City & Industrial Factory District plateaus clear
      existingRects.add(floatArrayOf(68f, 90f, 40f, 40f))
      existingRects.add(floatArrayOf(136f, -24f, 62f, 30f))
      existingRects.add(floatArrayOf(-18f, -180f, 30f, 30f))
      existingRects.add(floatArrayOf(-178f, -80f, 22f, 22f))
      existingRects.add(floatArrayOf(-158f, 168f, 26f, 26f))
      existingRects.add(floatArrayOf(24f, 172f, 22f, 22f))
      existingRects.add(floatArrayOf(154f, 148f, 22f, 22f))
      existingRects.add(floatArrayOf(-66f, 152f, 20f, 20f))
      existingRects.add(floatArrayOf(188f, 22f, 24f, 24f))
    } else {
      existingRects.add(floatArrayOf(82f, 44f, 40f, 40f))
      existingRects.add(floatArrayOf(92f, 112f, 64f, 34f))
      existingRects.add(floatArrayOf(-490f, 0f, 224f, 222f))
      existingRects.add(floatArrayOf(390f, 0f, 112f, 126f))
      existingRects.add(floatArrayOf(-48f, -118f, 24f, 24f))
      existingRects.add(floatArrayOf(18f, -88f, 20f, 20f))
      existingRects.add(floatArrayOf(-118f, -112f, 24f, 22f))
      existingRects.add(floatArrayOf(58f, -34f, 22f, 22f))
      existingRects.add(floatArrayOf(-44f, 128f, 22f, 22f))
      existingRects.add(floatArrayOf(-146f, -42f, 18f, 18f))
      existingRects.add(floatArrayOf(-108f, 10f, 18f, 18f))
      existingRects.add(floatArrayOf(188f, -84f, 20f, 18f))
    }

    // Generate candidate points offset cleanly from every road segment (both sides!)
    data class Candidate(
      val x: Float,
      val z: Float,
      val baseY: Float,
      val spread: Float,
      val roadDist: Float,
      val toRoadX: Float,
      val toRoadZ: Float,
      val hashOrder: Int,
    )

    val rng = java.util.Random(seed.toLong() + if (mapId == GameMapId.INDIA) 999L else 0L)
    val rawCandidates = ArrayList<Pair<Float, Float>>()

    // Sample alongside roads on both sides at comfortable setback distances
    val offsets = floatArrayOf(14f, 20f, 28f, 38f)
    for (seg in roads) {
      val segDx = seg.x2 - seg.x1
      val segDz = seg.z2 - seg.z1
      val len = hypot(segDx, segDz)
      if (len < 12f) continue
      val nx = -segDz / len
      val nz = segDx / len
      val steps = (len / 20f).toInt().coerceAtLeast(1)
      for (s in 1..steps) {
        val t = (s.toFloat()) / (steps + 1f)
        val rx = seg.x1 + segDx * t
        val rz = seg.z1 + segDz * t
        for (off in offsets) {
          rawCandidates.add((rx + nx * off) to (rz + nz * off))
          rawCandidates.add((rx - nx * off) to (rz - nz * off))
        }
      }
    }

    // Fallback wide grid on plains so even tight maps like India always fit all 15 houses cleanly
    val gridBound = if (mapId == GameMapId.INDIA) 240 else 360
    val gridStep = if (mapId == GameMapId.INDIA) 10 else 24
    for (gx in -gridBound..gridBound step gridStep) {
      for (gz in -gridBound..gridBound step gridStep) {
        rawCandidates.add(gx.toFloat() to gz.toFloat())
      }
    }

    val candidates = ArrayList<Candidate>(rawCandidates.size)
    val filterPadHalf = if (mapId == GameMapId.INDIA) 4.2f else 6.0f
    val minFilterRoadDist = if (mapId == GameMapId.INDIA) 5.0f else 7.5f
    val maxFilterSpread = if (mapId == GameMapId.INDIA) 4.0f else 2.6f
    for ((cx, cz) in rawCandidates) {
      if (!isFootprintOnLand(cx, cz, filterPadHalf, filterPadHalf, mapId)) continue
      val (roadDist, toRoadX, toRoadZ) = nearestRoadInfo(cx, cz, roads)
      if (roadDist < minFilterRoadDist) continue // Must not sit on roads
      val (spread, avgY) = terrainFlatnessSpread(cx, cz, filterPadHalf, filterPadHalf, mapId)
      if (spread > maxFilterSpread) continue
      candidates.add(Candidate(cx, cz, avgY, spread, roadDist, toRoadX, toRoadZ, rng.nextInt()))
    }

    // Prefer flat ground near roads AND close to central player spawn so houses are immediately visible
    val spawnX = world.playerSpawnX
    val spawnZ = world.playerSpawnZ
    val sortedCandidates =
      candidates.sortedWith(
        compareBy<Candidate>(
          {
            val ds = hypot(it.x - spawnX, it.z - spawnZ)
            when {
              ds <= 165f -> 0
              ds <= 255f -> 1
              else -> 2
            }
          },
          {
            when {
              it.spread <= 0.75f -> 0
              it.spread <= 1.35f -> 1
              it.spread <= 2.2f -> 2
              else -> 3
            }
          },
          { if (it.roadDist in 7.5f..28f) 0 else if (it.roadDist <= 55f) 1 else 2 },
          { it.hashOrder },
        )
      )

    val placed = ArrayList<PlacedModularHouse>(15)
    val pads = ArrayList<TerrainHeightfield.FlatHousePad>(15)
    var lootSeq = 0
    val typeCounters = HashMap<String, Int>()

    for (specId in queue) {
      val built = getBuiltHouse(specId)
      var chosen: Candidate? = null
      var chosenQ = 0
      var chosenHw = built.width * 0.5f
      var chosenHd = built.depth * 0.5f

      // Multi-pass: strict flatness & clear of existing props/houses (>= 12m gap)
      for (pass in 0..3) {
        val maxAllowedSpread = when (pass) { 0 -> 1.15f; 1 -> 1.85f; 2 -> 2.8f; else -> 4.2f }
        val existingGap = when (pass) { 0 -> 4.0f; 1 -> 2.0f; 2 -> 1.0f; else -> 0.5f }
        for (c in sortedCandidates) {
          if (c.spread > maxAllowedSpread) continue
          val q = quarterTurnFacing(c.toRoadX, c.toRoadZ)
          val (ww, wd) = rotateSizeXZ(built.width, built.depth, q)
          val hw = ww * 0.5f
          val hd = wd * 0.5f
          // Ensure actual rotated footprint is strictly on land
          if (!isFootprintOnLand(c.x, c.z, hw, hd, mapId)) continue
          // Ensure no overlap with roads along actual rotated corners & center
          if (c.roadDist < min(hw, hd) + 1.0f) continue
          if (nearestRoadInfo(c.x - hw, c.z - hd, roads).first < 1.0f ||
            nearestRoadInfo(c.x + hw, c.z - hd, roads).first < 1.0f ||
            nearestRoadInfo(c.x - hw, c.z + hd, roads).first < 1.0f ||
            nearestRoadInfo(c.x + hw, c.z + hd, roads).first < 1.0f
          ) {
            continue
          }
          // Check >= 12 m apart from every previously placed modular house (ALWAYS strict!)
          var tooClose = false
          for (p in placed) {
            val edgeGapX = abs(c.x - p.centerX) - (hw + p.halfW)
            val edgeGapZ = abs(c.z - p.centerZ) - (hd + p.halfD)
            val edgeDist = max(edgeGapX, edgeGapZ)
            if (edgeDist < MIN_HOUSE_GAP_M) {
              tooClose = true
              break
            }
          }
          if (tooClose) continue

          // Check existing buildings/landmarks/spawn pads
          var hitsExisting = false
          for (er in existingRects) {
            if (footprintOverlapsRect(c.x, c.z, hw, hd, er[0], er[1], er[2], er[3], existingGap)) {
              hitsExisting = true
              break
            }
          }
          if (hitsExisting) continue

          chosen = c
          chosenQ = q
          chosenHw = hw
          chosenHd = hd
          break
        }
        if (chosen != null) break
      }

      if (chosen == null) {
        // Guaranteed fallback on clear open land off roads so count is always exactly 6/4/3/2 = 15
        for (c in sortedCandidates) {
          val q = quarterTurnFacing(c.toRoadX, c.toRoadZ)
          val (ww, wd) = rotateSizeXZ(built.width, built.depth, q)
          val hw = ww * 0.5f
          val hd = wd * 0.5f
          if (!isFootprintOnLand(c.x, c.z, hw, hd, mapId)) continue
          if (nearestRoadInfo(c.x - hw, c.z - hd, roads).first < 0.8f ||
            nearestRoadInfo(c.x + hw, c.z - hd, roads).first < 0.8f ||
            nearestRoadInfo(c.x - hw, c.z + hd, roads).first < 0.8f ||
            nearestRoadInfo(c.x + hw, c.z + hd, roads).first < 0.8f
          ) {
            continue
          }
          val tooClose =
            placed.any { p ->
              val dx = abs(c.x - p.centerX) - (hw + p.halfW)
              val dz = abs(c.z - p.centerZ) - (hd + p.halfD)
              max(dx, dz) < MIN_HOUSE_GAP_M
            }
          if (tooClose) continue
          chosen = c
          chosenQ = q
          chosenHw = hw
          chosenHd = hd
          break
        }
      }

      val c = chosen ?: continue
      val typeIdx = (typeCounters[specId] ?: 0) + 1
      typeCounters[specId] = typeIdx
      val instanceId = "mh_${specId}_$typeIdx"
      // Snap baseY cleanly slightly above sea level so ground floor slab top rests flush on flattened pad
      val baseY = max(0.25f, round3(c.baseY))
      val placedHouse =
        instantiatePlacedHouse(
          instanceId = instanceId,
          built = built,
          px = round3(c.x),
          py = baseY,
          pz = round3(c.z),
          quarters = chosenQ,
          lootSeqStart = lootSeq,
        )
      lootSeq += built.loot.size
      placed.add(placedHouse)
      pads.add(
        TerrainHeightfield.FlatHousePad(
          cx = placedHouse.centerX,
          cz = placedHouse.centerZ,
          halfW = chosenHw + 2.0f,
          halfD = chosenHd + 2.0f,
          elevationY = baseY - FLOOR_PAD_DROP_M,
        )
      )
    }

    // Level the terrain under each placed house
    TerrainHeightfield.setModularHousePads(mapId, pads)
    return placed
  }

  /**
   * Upgrades every empty `glb_house_*` static shell in [world.glbBuildings] into a full,
   * enterable modular house built from `/houses.js` (rooms, inner doorways, staircases to upper
   * floors/roof, balconies, open front doors, glass windows without colliders, furniture props,
   * loot points, and warm interior lights), keeping each house's original id, name, and location.
   */
  fun upgradeExistingGlbHousesToModular(
    world: WorldData,
    mapId: GameMapId,
    existingModularHouses: List<PlacedModularHouse>,
    lootSeqStart: Int = 500,
  ): List<PlacedModularHouse> {
    val glbHouses = world.glbBuildings.filter { it.id.startsWith("glb_house_") }
    if (glbHouses.isEmpty()) return emptyList()

    val roads =
      when (mapId) {
        GameMapId.INDIA -> TerrainHeightfield.indiaRoadSegments
        GameMapId.NEXTERA -> TerrainHeightfield.nexteraRoadSegments
      }

    // Preserve pads for already-placed modular houses and append pads for all upgraded houses
    val allPads = ArrayList<TerrainHeightfield.FlatHousePad>(existingModularHouses.size + glbHouses.size)
    for (p in existingModularHouses) {
      allPads.add(
        TerrainHeightfield.FlatHousePad(
          cx = p.centerX,
          cz = p.centerZ,
          halfW = p.halfW + 2.0f,
          halfD = p.halfD + 2.0f,
          elevationY = p.baseY - FLOOR_PAD_DROP_M,
        )
      )
    }

    val upgraded = ArrayList<PlacedModularHouse>(glbHouses.size)
    var lootSeq = lootSeqStart
    val packCycle = arrayOf("townhouse", "apartment", "townhouse", "farmhouse")

    for ((idx, b) in glbHouses.withIndex()) {
      val specId =
        when (b.id) {
          "glb_house_center_farm" -> "townhouse"
          "glb_house_center_sw_a" -> "apartment"
          "glb_house_center_sw_b" -> "farmhouse"
          "glb_house_center_east_a" -> "townhouse"
          "glb_house_center_east_b" -> "apartment"
          else ->
            when {
              b.assetPath.startsWith("cityv2_house_") && b.targetMaxHorizontalMeters >= 34f -> "apartment"
              b.assetPath.startsWith("cityv2_house_") -> "townhouse"
              else -> packCycle[(idx + abs(b.id.hashCode())) % packCycle.size]
            }
        }
      val built = getBuiltHouse(specId)
      val (_, toRoadX, toRoadZ) = nearestRoadInfo(b.x, b.z, roads)
      val q = quarterTurnFacing(toRoadX, toRoadZ)
      val (ww, wd) = rotateSizeXZ(built.width, built.depth, q)
      val hw = ww * 0.5f
      val hd = wd * 0.5f
      val baseY = max(0.25f, round3(max(b.y + 0.04f, TerrainHeightfield.elevationAt(b.x, b.z, mapId))))
      val placed =
        instantiatePlacedHouse(
          instanceId = b.id,
          built = built,
          px = round3(b.x),
          py = baseY,
          pz = round3(b.z),
          quarters = q,
          lootSeqStart = lootSeq,
          displayNameOverride = b.name,
        )
      lootSeq += built.loot.size
      upgraded.add(placed)
      allPads.add(
        TerrainHeightfield.FlatHousePad(
          cx = placed.centerX,
          cz = placed.centerZ,
          halfW = hw + 2.0f,
          halfD = hd + 2.0f,
          elevationY = baseY - FLOOR_PAD_DROP_M,
        )
      )
    }

    TerrainHeightfield.setModularHousePads(mapId, allPads)
    return upgraded
  }

  /**
   * Downward raycast against streamed modular house colliders at `(x, z)` from `curY + CHARACTER_STEP_UP`.
   * Returns highest walkable top `maxY` covering `(x, z)` that is reachable via step-up, or `null` if none.
   */
  fun downwardRaycastGroundY(
    activeHouses: List<PlacedModularHouse>,
    x: Float,
    z: Float,
    curY: Float,
    stepUpAllowance: Float = CHARACTER_STEP_UP,
  ): Float? {
    val maxReachY = curY + stepUpAllowance
    var bestY: Float? = null
    for (h in activeHouses) {
      if (x < h.centerX - h.halfW - 1.8f || x > h.centerX + h.halfW + 1.8f ||
        z < h.centerZ - h.halfD - 1.8f || z > h.centerZ + h.halfD + 1.8f
      ) {
        continue
      }
      for (box in h.colliders) {
        if (box.maxY > maxReachY) continue
        if (x in box.minX..box.maxX && z in box.minZ..box.maxZ) {
          if (bestY == null || box.maxY > bestY) {
            bestY = box.maxY
          }
        }
      }
    }
    return bestY
  }

  /**
   * Updates active streamed houses around `(px, pz)` using hysteresis:
   * - Adds a house when distance <= [STREAM_ADD_DIST_M] (200 m)
   * - Removes a house when distance > [STREAM_REMOVE_DIST_M] (300 m)
   * Returns `true` if the active set changed.
   */
  fun updateStreaming(
    allHouses: List<PlacedModularHouse>,
    activeIds: MutableSet<String>,
    px: Float,
    pz: Float,
  ): Boolean {
    var changed = false
    for (h in allHouses) {
      val dist = hypot(h.centerX - px, h.centerZ - pz)
      val currentlyActive = h.instanceId in activeIds
      if (!currentlyActive && dist <= STREAM_ADD_DIST_M) {
        activeIds.add(h.instanceId)
        changed = true
      } else if (currentlyActive && dist > STREAM_REMOVE_DIST_M) {
        activeIds.remove(h.instanceId)
        changed = true
      }
    }
    return changed
  }

  /** Returns up to [maxLightsTotal] closest warm interior lights from houses within 25 m of `(px, pz)`. */
  fun collectActiveWarmLights(
    activeHouses: List<PlacedModularHouse>,
    px: Float,
    pz: Float,
    maxLightsTotal: Int = 8,
  ): List<WorldLightPoint> {
    if (activeHouses.isEmpty()) return emptyList()
    val candidates = ArrayList<Pair<Float, WorldLightPoint>>()
    for (h in activeHouses) {
      val houseDist = hypot(h.centerX - px, h.centerZ - pz)
      if (houseDist > INTERIOR_LIGHT_ACTIVATION_M) continue
      for (light in h.interiorLights.take(MAX_LIGHTS_PER_HOUSE)) {
        candidates.add(hypot(light.x - px, light.z - pz) to light)
      }
    }
    if (candidates.isEmpty()) return emptyList()
    candidates.sortBy { it.first }
    return candidates.take(maxLightsTotal).map { it.second }
  }
}
