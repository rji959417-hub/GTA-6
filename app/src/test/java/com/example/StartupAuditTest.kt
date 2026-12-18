package com.example

import com.example.game.audio.SoundEngine
import com.example.game.gl.FbxAnimLoader
import com.example.game.gl.GlbLoader
import com.example.game.gl.MeshBuilder
import com.example.game.gl.ViceShaders
import com.example.game.state.GameMapId
import com.example.game.state.GameSimulation
import com.example.game.world.TerrainHeightfield
import com.example.game.world.WorldBuilder
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StartupAuditTest {
  @Test
  fun coldStartPipelineAndAssetsBenchmarkWithoutCrashOrOverflow() {
    val t0 = System.nanoTime()
    val nextera = WorldBuilder.buildKeyBayside()
    val tWorld = (System.nanoTime() - t0) / 1_000_000L

    val t1 = System.nanoTime()
    val sim = GameSimulation(nextera)
    val snap = sim.snapshotHud(false)
    repeat(10) { sim.step(0.016f) }
    val tSim = (System.nanoTime() - t1) / 1_000_000L

    assertTrue(snap.playerHealth > 0)

    val t2 = System.nanoTime()
    TerrainHeightfield.activeMap = GameMapId.NEXTERA
    val nexteraChunks = MeshBuilder.buildPanoramaTerrainChunksCpuData(GameMapId.NEXTERA)
    val tNexteraTerrain = (System.nanoTime() - t2) / 1_000_000L
    assertTrue("Nextera terrain chunks must be non-empty", nexteraChunks.isNotEmpty())
    for ((idx, c) in nexteraChunks.withIndex()) {
      val vertCount = c.verts.size / 8
      assertTrue("Nextera chunk $idx vertex count $vertCount exceeds signed Short range", vertCount <= 32767)
    }

    val t3 = System.nanoTime()
    val india = WorldBuilder.buildIndiaMap()
    TerrainHeightfield.activeMap = GameMapId.INDIA
    val indiaChunks = MeshBuilder.buildPanoramaTerrainChunksCpuData(GameMapId.INDIA)
    val tIndiaTerrain = (System.nanoTime() - t3) / 1_000_000L
    assertTrue("India world must have trees", india.trees.isNotEmpty())
    assertTrue("India terrain chunks must be non-empty", indiaChunks.isNotEmpty())
    for ((idx, c) in indiaChunks.withIndex()) {
      val vertCount = c.verts.size / 8
      assertTrue("India chunk $idx vertex count $vertCount exceeds signed Short range", vertCount <= 32767)
    }

    // Verify quick fallback terrain builds rapidly for both maps and explicit mapId ignores global activeMap
    TerrainHeightfield.activeMap = GameMapId.NEXTERA
    val quickIndia = MeshBuilder.buildQuickFallbackTerrainChunksCpuData(GameMapId.INDIA)
    assertTrue("Quick fallback terrain must be non-empty", quickIndia.isNotEmpty())
    for (c in quickIndia) {
      assertTrue((c.verts.size / 8) <= 32767)
    }
    assertEquals(
      TerrainHeightfield.elevationAt(-52f, -198f, GameMapId.INDIA),
      run {
        TerrainHeightfield.activeMap = GameMapId.INDIA
        TerrainHeightfield.elevationAt(-52f, -198f)
      },
      1e-5f,
    )

    val glbFile =
      listOf(
        File("public/assets/aistudio/freefire_3d_model_charector.glb"),
        File("../public/assets/aistudio/freefire_3d_model_charector.glb"),
      ).firstOrNull { it.isFile }
    assertNotNull("Hero GLB must exist", glbFile)
    val t4 = System.nanoTime()
    val parsedGlb =
      GlbLoader.parseGlbBytes(
        glbFile!!.readBytes(),
        targetHeightMeters = com.example.game.gl.GlbGpuModel.TARGET_HERO_HEIGHT_METERS,
      )
    val tGlb = (System.nanoTime() - t4) / 1_000_000L
    assertTrue("Hero GLB must parse parts", parsedGlb.parts.isNotEmpty())

    val fbxFile =
      listOf(
        File("public/assets/aistudio/Gunplay.fbx"),
        File("../public/assets/aistudio/Gunplay.fbx"),
      ).firstOrNull { it.isFile }
    assertNotNull("Gunplay.fbx must exist", fbxFile)
    val t5 = System.nanoTime()
    val fbxClip = FbxAnimLoader.parseFbxBytes(fbxFile!!.readBytes(), fallbackName = "Gunplay")
    val tFbx = (System.nanoTime() - t5) / 1_000_000L
    assertNotNull("Gunplay.fbx must parse cleanly", fbxClip)

    val fastRunFile =
      listOf(
        File("Fast_Run.fbx"),
        File("../Fast_Run.fbx"),
        File("public/assets/aistudio/Fast_Run.fbx"),
        File("../public/assets/aistudio/Fast_Run.fbx"),
      ).firstOrNull { it.isFile }
    assertNotNull("Fast_Run.fbx must exist", fastRunFile)
    val fastRunClip = FbxAnimLoader.parseFbxBytes(fastRunFile!!.readBytes(), fallbackName = "Fast_Run.fbx")
    assertTrue("Fast_Run.fbx must contain curve tracks", fastRunClip.hasCurveTracks())
    assertTrue("Fast_Run.fbx duration must be > 0.35s", fastRunClip.durationSec > 0.35f)

    val idleFile =
      listOf(
        File("Idle.fbx"),
        File("../Idle.fbx"),
        File("public/assets/aistudio/Idle.fbx"),
        File("../public/assets/aistudio/Idle.fbx"),
      ).firstOrNull { it.isFile }
    assertNotNull("Idle.fbx must exist", idleFile)
    val idleClip = FbxAnimLoader.parseFbxBytes(idleFile!!.readBytes(), fallbackName = "Idle.fbx")
    assertTrue("Idle.fbx must contain curve tracks", idleClip.hasCurveTracks())
    assertTrue("Idle.fbx duration must be > 0.5s", idleClip.durationSec > 0.5f)

    assertFalse(File("Fast Run.fbx").exists())
    assertFalse(File("Fast Run .fbx").exists())
    assertFalse(File("../Fast Run .fbx").exists())
    assertFalse(File("public/assets/aistudio/Fast Run.fbx").exists())
    assertFalse(File("public/assets/aistudio/fast run.fbx").exists())

    val bgmAsset = SoundEngine.resolveBackgroundMusicAssetName(arrayOf("bagraund music mp3.mpeg", "bagraund_music_mp3_e099e810.mpeg"))
    assertNotNull("BGM asset must resolve", bgmAsset)

    assertEquals("Nextera must scatter 80 forest trees", 80, nextera.forestTrees.size)
    assertEquals("India must scatter 80 forest trees", 80, india.forestTrees.size)
    for (tree in nextera.forestTrees) {
      assertTrue("Tree scale must be in [0.8, 1.3] (got ${tree.scale})", tree.scale in 0.8f..1.3f)
      assertTrue("Tree yaw must be in [0, 360)", tree.yawDeg in 0f..360f)
      val expectedY = TerrainHeightfield.elevationAt(tree.x, tree.z, GameMapId.NEXTERA) - 0.08f
      assertEquals("Tree must rest at terrain ground height", expectedY, tree.y, 0.02f)
    }
    for (tree in india.forestTrees) {
      assertTrue("India tree scale must be in [0.8, 1.3] (got ${tree.scale})", tree.scale in 0.8f..1.3f)
      val expectedY = TerrainHeightfield.elevationAt(tree.x, tree.z, GameMapId.INDIA) - 0.08f
      assertEquals("India tree must rest at terrain ground height", expectedY, tree.y, 0.02f)
    }

    println(
      "STARTUP_AUDIT_TIMINGS worldMs=$tWorld simMs=$tSim nexteraTerrainMs=$tNexteraTerrain " +
        "indiaTerrainMs=$tIndiaTerrain glbMs=$tGlb fbxMs=$tFbx",
    )
  }

  @Test
  fun fallbackShadersAreMinimalCompatibleEs20() {
    val fallbacks =
      listOf(
        ViceShaders.SKY_FRAGMENT_FALLBACK,
        ViceShaders.WORLD_VERTEX_FALLBACK,
        ViceShaders.WORLD_FRAGMENT_FALLBACK,
        ViceShaders.WATER_VERTEX_FALLBACK,
        ViceShaders.WATER_FRAGMENT_FALLBACK,
      )
    for (src in fallbacks) {
      assertTrue(src.isNotBlank())
      assertFalse(src.contains("GL_EXT_frag_depth"))
    }
    assertTrue(ViceShaders.WORLD_VERTEX_FALLBACK.contains("aPos"))
    assertTrue(ViceShaders.WORLD_VERTEX_FALLBACK.contains("gl_Position"))
    assertTrue(ViceShaders.WORLD_FRAGMENT_FALLBACK.contains("gl_FragColor"))
    assertTrue(ViceShaders.SKY_FRAGMENT_FALLBACK.contains("gl_FragColor"))
    assertTrue(ViceShaders.WATER_FRAGMENT_FALLBACK.contains("gl_FragColor"))
    val treeFrag = ViceShaders.treeInstancedFragment(false)
    assertTrue("Tree fragment shader must support alphaTest cutout", treeFrag.contains("uAlphaTest"))
    assertTrue("Tree fragment shader must flip normals for double-sided leaves", treeFrag.contains("gl_FrontFacing"))
  }
}
