package com.example.game.gl

import com.example.game.world.MaterialSurface
import com.example.game.world.ModularHouseSystem
import com.example.game.world.PropBoxSpec
import kotlin.math.roundToInt

/**
 * Static GPU mesh batch for a single placed modular house.
 * Merges ~60-140 individual box draw calls per house into ~6-8 VBO draw calls
 * grouped by `(color, material surface, metallic, roughness, emissive)`,
 * eliminating per-box uniform churn and lag.
 */
internal class ModularHouseGpuBatch(
  val opaqueGroups: List<OpaqueBatchGroup>,
  val glassMesh: Mesh?,
  val glassColor: FloatArray,
) {
  class OpaqueBatchGroup(
    val mesh: Mesh,
    val color: FloatArray,
    val surfaceId: Int,
    val metallic: Float,
    val roughness: Float,
    val emissive: Float,
  )

  fun release() {
    for (g in opaqueGroups) g.mesh.release()
    glassMesh?.release()
  }

  companion object {
    // 24 verts per box, max 65535 unsigned short indices -> keep well under limit (1500 boxes * 24 = 36000 verts).
    private const val MAX_BOXES_PER_MESH = 1500

    private val CUBE_VERTS =
      floatArrayOf(
        // Front (+Z)
        -0.5f, -0.5f, 0.5f, 0f, 0f, 1f, 0f, 1f,
        0.5f, -0.5f, 0.5f, 0f, 0f, 1f, 1f, 1f,
        0.5f, 0.5f, 0.5f, 0f, 0f, 1f, 1f, 0f,
        -0.5f, 0.5f, 0.5f, 0f, 0f, 1f, 0f, 0f,
        // Back (-Z)
        0.5f, -0.5f, -0.5f, 0f, 0f, -1f, 0f, 1f,
        -0.5f, -0.5f, -0.5f, 0f, 0f, -1f, 1f, 1f,
        -0.5f, 0.5f, -0.5f, 0f, 0f, -1f, 1f, 0f,
        0.5f, 0.5f, -0.5f, 0f, 0f, -1f, 0f, 0f,
        // Right (+X)
        0.5f, -0.5f, 0.5f, 1f, 0f, 0f, 0f, 1f,
        0.5f, -0.5f, -0.5f, 1f, 0f, 0f, 1f, 1f,
        0.5f, 0.5f, -0.5f, 1f, 0f, 0f, 1f, 0f,
        0.5f, 0.5f, 0.5f, 1f, 0f, 0f, 0f, 0f,
        // Left (-X)
        -0.5f, -0.5f, -0.5f, -1f, 0f, 0f, 0f, 1f,
        -0.5f, -0.5f, 0.5f, -1f, 0f, 0f, 1f, 1f,
        -0.5f, 0.5f, 0.5f, -1f, 0f, 0f, 1f, 0f,
        -0.5f, 0.5f, -0.5f, -1f, 0f, 0f, 0f, 0f,
        // Top (+Y)
        -0.5f, 0.5f, 0.5f, 0f, 1f, 0f, 0f, 1f,
        0.5f, 0.5f, 0.5f, 0f, 1f, 0f, 1f, 1f,
        0.5f, 0.5f, -0.5f, 0f, 1f, 0f, 1f, 0f,
        -0.5f, 0.5f, -0.5f, 0f, 1f, 0f, 0f, 0f,
        // Bottom (-Y)
        -0.5f, -0.5f, -0.5f, 0f, -1f, 0f, 0f, 1f,
        0.5f, -0.5f, -0.5f, 0f, -1f, 0f, 1f, 1f,
        0.5f, -0.5f, 0.5f, 0f, -1f, 0f, 1f, 0f,
        -0.5f, -0.5f, 0.5f, 0f, -1f, 0f, 0f, 0f,
      )

    private val CUBE_INDICES =
      shortArrayOf(
        0, 1, 2, 0, 2, 3,
        4, 5, 6, 4, 6, 7,
        8, 9, 10, 8, 10, 11,
        12, 13, 14, 12, 14, 15,
        16, 17, 18, 16, 18, 19,
        20, 21, 22, 20, 22, 23,
      )

    private data class BucketKey(
      val r: Int,
      val g: Int,
      val b: Int,
      val surfaceId: Int,
      val metallicQ: Int,
      val roughnessQ: Int,
      val emissiveQ: Int,
    )

    fun build(house: ModularHouseSystem.PlacedModularHouse): ModularHouseGpuBatch {
      val buckets = LinkedHashMap<BucketKey, ArrayList<PropBoxSpec>>()
      for (box in house.opaqueBoxes) {
        val key =
          BucketKey(
            r = (box.color[0] * 255f).roundToInt().coerceIn(0, 255),
            g = (box.color[1] * 255f).roundToInt().coerceIn(0, 255),
            b = (box.color[2] * 255f).roundToInt().coerceIn(0, 255),
            surfaceId = box.surface.id,
            metallicQ = (box.metallic * 100f).roundToInt(),
            roughnessQ = (box.roughness * 100f).roundToInt(),
            emissiveQ = (box.emissive * 100f).roundToInt(),
          )
        buckets.getOrPut(key) { ArrayList() }.add(box)
      }

      val opaqueGroups = ArrayList<OpaqueBatchGroup>(buckets.size)
      for ((_, boxes) in buckets) {
        val sample = boxes[0]
        var offset = 0
        while (offset < boxes.size) {
          val end = (offset + MAX_BOXES_PER_MESH).coerceAtMost(boxes.size)
          val mesh = buildBoxBatchMesh(boxes.subList(offset, end))
          opaqueGroups.add(
            OpaqueBatchGroup(
              mesh = mesh,
              color = sample.color.copyOf(),
              surfaceId = sample.surface.id,
              metallic = sample.metallic,
              roughness = sample.roughness,
              emissive = sample.emissive,
            )
          )
          offset = end
        }
      }

      val glassMesh =
        if (house.glassBoxes.isNotEmpty()) {
          val count = house.glassBoxes.size.coerceAtMost(MAX_BOXES_PER_MESH)
          buildBoxBatchMesh(house.glassBoxes.subList(0, count))
        } else {
          null
        }
      val glassColor =
        if (house.glassBoxes.isNotEmpty()) {
          house.glassBoxes[0].color.copyOf()
        } else {
          floatArrayOf(0.55f, 0.78f, 0.90f)
        }
      return ModularHouseGpuBatch(opaqueGroups, glassMesh, glassColor)
    }

    private fun buildBoxBatchMesh(boxes: List<PropBoxSpec>): Mesh {
      val boxCount = boxes.size
      val verts = FloatArray(boxCount * 24 * 8)
      val indices = ShortArray(boxCount * 36)
      var vOut = 0
      var iOut = 0

      for ((bi, box) in boxes.withIndex()) {
        val cx = box.cx
        val cy = box.cy
        val cz = box.cz
        val sx = box.sx
        val sy = box.sy
        val sz = box.sz
        val baseVert = bi * 24

        var src = 0
        for (v in 0 until 24) {
          val px = CUBE_VERTS[src]
          val py = CUBE_VERTS[src + 1]
          val pz = CUBE_VERTS[src + 2]
          val nx = CUBE_VERTS[src + 3]
          val ny = CUBE_VERTS[src + 4]
          val nz = CUBE_VERTS[src + 5]
          val u = CUBE_VERTS[src + 6]
          val uvY = CUBE_VERTS[src + 7]
          src += 8

          verts[vOut] = cx + px * sx
          verts[vOut + 1] = cy + py * sy
          verts[vOut + 2] = cz + pz * sz
          verts[vOut + 3] = nx
          verts[vOut + 4] = ny
          verts[vOut + 5] = nz
          // World-proportional UV tiling avoids stretching across long walls vs small props
          val tileU: Float
          val tileV: Float
          when {
            ny != 0f -> {
              tileU = (if (u > 0.5f) sx else 0f) * 0.45f
              tileV = (if (uvY > 0.5f) sz else 0f) * 0.45f
            }
            nx != 0f -> {
              tileU = (if (u > 0.5f) sz else 0f) * 0.45f
              tileV = (if (uvY > 0.5f) sy else 0f) * 0.45f
            }
            else -> {
              tileU = (if (u > 0.5f) sx else 0f) * 0.45f
              tileV = (if (uvY > 0.5f) sy else 0f) * 0.45f
            }
          }
          verts[vOut + 6] = tileU
          verts[vOut + 7] = tileV
          vOut += 8
        }

        for (k in CUBE_INDICES.indices) {
          indices[iOut++] = (baseVert + CUBE_INDICES[k]).toShort()
        }
      }
      return Mesh(verts, indices, isDynamic = false)
    }
  }
}
