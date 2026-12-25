package com.example

import com.example.game.audio.AudioConfig
import com.example.game.audio.AudioRuleMath
import com.example.game.audio.CompressorConfig
import com.example.game.audio.PositionalRules
import com.example.game.audio.SoundEngine
import com.example.game.state.WeaponType
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundEngineTest {
  @Test
  fun resolveBackgroundMusicAssetNamePrioritizesBagraundMusicMp3() {
    val files =
      arrayOf(
        "freefire_3d_model_charector.glb",
        "Gunplay.fbx",
        "ambient_wind.wav",
        "lobby_theme.mp3",
        "bagraund music.mp3",
      )
    assertEquals("bagraund music.mp3", SoundEngine.resolveBackgroundMusicAssetName(files))

    val underscoreFiles = arrayOf("intro.mp4", "bagraund_music.mp3")
    assertEquals("bagraund_music.mp3", SoundEngine.resolveBackgroundMusicAssetName(underscoreFiles))

    val doubleExtNamed = arrayOf("bagraund music mp3.mp3", "other.mp3")
    assertEquals("bagraund music mp3.mp3", SoundEngine.resolveBackgroundMusicAssetName(doubleExtNamed))

    val mpegNamed = arrayOf("11_314766d8.mp4", "Gunplay.fbx", "bagraund music mp3.mpeg")
    assertEquals("bagraund music mp3.mpeg", SoundEngine.resolveBackgroundMusicAssetName(mpegNamed))

    val mpegHashed = arrayOf("11_314766d8.mp4", "bagraund_music_mp3_e099e810.mpeg")
    assertEquals("bagraund_music_mp3_e099e810.mpeg", SoundEngine.resolveBackgroundMusicAssetName(mpegHashed))
  }

  @Test
  fun resolveBackgroundMusicAssetNameFallsBackGracefullyAndIgnoresNonAudio() {
    assertEquals(
      "background_music.mp3",
      SoundEngine.resolveBackgroundMusicAssetName(arrayOf("model.glb", "effect.wav", "background_music.mp3")),
    )
    assertEquals(
      "custom_song.ogg",
      SoundEngine.resolveBackgroundMusicAssetName(arrayOf("banner.png", "custom_song.ogg")),
    )
    assertNull(SoundEngine.resolveBackgroundMusicAssetName(arrayOf("Gunplay.fbx", "character.glb", "clip.mp4")))
    assertNull(
      SoundEngine.resolveBackgroundMusicAssetName(
        arrayOf("Ambient birds loop.mpeg", "gunshot auto.mpeg", "Footsteps run loop.mpeg")
      )
    )
  }

  @Test
  fun computeEffectiveBgmVolumeRespectsMuteSettingsAndBackgroundPolicy() {
    assertEquals(0f, SoundEngine.computeEffectiveBgmVolume(60, isMuted = true, appInBackground = false, activeInDeviceBackground = false), 0.0001f)
    assertEquals(0f, SoundEngine.computeEffectiveBgmVolume(60, isMuted = false, appInBackground = true, activeInDeviceBackground = false), 0.0001f)
    assertEquals(0f, SoundEngine.computeEffectiveBgmVolume(60, isMuted = false, appInBackground = false, activeInDeviceBackground = false, inMatch = true), 0.0001f)
    assertEquals(0f, SoundEngine.computeEffectiveBgmVolume(100, isMuted = false, appInBackground = false, activeInDeviceBackground = true, inMatch = true), 0.0001f)
    assertTrue(
      "Background playback must stay audible when activeInDeviceBackground is enabled",
      SoundEngine.computeEffectiveBgmVolume(60, isMuted = false, appInBackground = true, activeInDeviceBackground = true) > 0.25f,
    )
    assertEquals(0f, SoundEngine.computeEffectiveBgmVolume(0, isMuted = false, appInBackground = false, activeInDeviceBackground = false), 0.0001f)

    val low = SoundEngine.computeEffectiveBgmVolume(25, isMuted = false, appInBackground = false, activeInDeviceBackground = false)
    val mid = SoundEngine.computeEffectiveBgmVolume(60, isMuted = false, appInBackground = false, activeInDeviceBackground = false)
    val max = SoundEngine.computeEffectiveBgmVolume(100, isMuted = false, appInBackground = false, activeInDeviceBackground = false)
    assertTrue(low > 0f && low < mid && mid < max)
    assertEquals(1f, max, 0.0001f)
  }

  @Test
  fun parseRootAudioJsonAndResolveAllTwelveMpegAssets() {
    val rootJson = File("../audio.json").takeIf { it.exists() } ?: File("audio.json")
    val cfg = AudioConfig.parse(if (rootJson.exists()) rootJson.readText() else null)

    assertEquals(12, cfg.sounds.size)
    assertEquals(10, cfg.rules.mix.maxGunshotVoices)
    assertEquals(-12f, cfg.rules.mix.compressor.thresholdDb, 0.01f)
    assertEquals(6f, cfg.rules.mix.compressor.ratio, 0.01f)
    assertEquals(60f, cfg.rules.positional.lowpassBeyondMeters, 0.01f)
    assertEquals(2500f, cfg.rules.positional.lowpassHz, 0.01f)
    assertEquals(600f, cfg.rules.ambient.insideHouseLowpassHz, 0.01f)
    assertEquals(0.4f, cfg.rules.ambient.insideHouseGainMult, 0.01f)
    assertEquals(6f, cfg.rules.vehicle.revCooldownSec, 0.01f)

    val rootAssetNames =
      listOf(
        "Ambient birds loop.mpeg",
        "ambient nature loop.mpeg",
        "car horn.mpeg",
        "Engine loop.mpeg",
        "engine rev.mpeg",
        "Footsteps run loop.mpeg",
        "gunshot auto.mpeg",
        "gunshot single.mpeg",
        "Reload rifle.mpeg",
        "reload smg.mpeg",
        "water splash a.mpeg",
        "water splash b.mpeg",
      )
    for (sound in cfg.sounds.values) {
      val resolved = AudioRuleMath.resolveAssetName(rootAssetNames, sound.id, sound.file)
      assertTrue("Expected match for ${sound.id}", resolved != null)
    }
    assertEquals(
      "Footsteps run loop.mpeg",
      AudioRuleMath.resolveAssetName(rootAssetNames, "footsteps_run_loop", "footsteps_run_loop.mp3"),
    )
    assertEquals(
      "sounds/reload_smg.mp3",
      AudioRuleMath.resolveAssetName(listOf("sounds/reload_smg.mp3"), "reload_smg", "reload_smg.mp3"),
    )
  }

  @Test
  fun weaponAudioAndReloadRulesMatchAudioJsonSpec() {
    val cfg = AudioConfig.defaultConfig()
    assertEquals("AK47", AudioRuleMath.weaponAudioKey(WeaponType.AK47))
    assertEquals("RPK16", AudioRuleMath.weaponAudioKey(WeaponType.RPK_16))
    assertEquals("GUN", AudioRuleMath.weaponAudioKey(WeaponType.CLASSIC_GUN))
    assertEquals("BIZON", AudioRuleMath.weaponAudioKey(WeaponType.PP19_BIZON))
    assertEquals("reload_smg", AudioRuleMath.reloadSampleId(WeaponType.MP5, cfg.rules.reload))
    assertEquals("reload_rifle", AudioRuleMath.reloadSampleId(WeaponType.AK47, cfg.rules.reload))
    assertEquals("reload_rifle", AudioRuleMath.reloadSampleId(WeaponType.M60, cfg.rules.reload))

    assertEquals(0.8f, AudioRuleMath.computeReloadPlaybackRate(0.5f, 3.0f), 0.001f)
    assertEquals(1.3f, AudioRuleMath.computeReloadPlaybackRate(5.0f, 1.5f), 0.001f)
    assertEquals(1.0f, AudioRuleMath.computeReloadPlaybackRate(2.4f, 2.4f), 0.001f)
  }

  @Test
  fun footstepsVehicleWaterPositionalAndCompressorMath() {
    val cfg = AudioConfig.defaultConfig()
    // Footsteps crouch multipliers & clamping
    assertEquals(0.6f, AudioRuleMath.computeFootstepRate(0.5f, 4.2f, isCrouching = false, cfg.rules.footsteps), 0.001f)
    assertEquals(1.2f, AudioRuleMath.computeFootstepRate(8.0f, 4.2f, isCrouching = false, cfg.rules.footsteps), 0.001f)
    assertEquals(0.75f, AudioRuleMath.computeFootstepRate(4.2f, 4.2f, isCrouching = true, cfg.rules.footsteps), 0.001f)
    assertEquals(0.28f, AudioRuleMath.computeFootstepGain(0.7f, isCrouching = true, cfg.rules.footsteps), 0.001f)

    // Vehicle rate & gain
    assertEquals(0.8f, AudioRuleMath.computeVehicleEngineRate(0f, 25f), 0.001f)
    assertEquals(1.7f, AudioRuleMath.computeVehicleEngineRate(25f, 25f), 0.001f)
    assertEquals(0.12f, AudioRuleMath.computeVehicleEngineGain(0.3f, 0f, 25f), 0.001f)
    assertEquals(0.3f, AudioRuleMath.computeVehicleEngineGain(0.3f, 25f, 25f), 0.001f)

    // Water splash fallSpeed scaling
    assertEquals(0.725f, AudioRuleMath.computeWaterSplashGain(1.45f, 0f), 0.001f)
    assertEquals(1.45f, AudioRuleMath.computeWaterSplashGain(1.45f, 12f), 0.001f)
    assertEquals(1.45f, AudioRuleMath.computeWaterSplashGain(1.45f, 30f), 0.001f)

    // Positional stereo pan, distance attenuation, and >60m lowpass
    val rules = PositionalRules(refDistance = 5f, maxDistance = 150f, rolloff = 1.2f, lowpassBeyondMeters = 60f, lowpassHz = 2500f)
    val closeRight = AudioRuleMath.computePositionalMix(10f, 0f, 0f, rightX = 1f, rightZ = 0f, rules = rules)
    assertTrue(closeRight.rightGain > closeRight.leftGain)
    assertFalse(closeRight.applyLowpass)

    val farLeft = AudioRuleMath.computePositionalMix(-75f, 0f, 0f, rightX = 1f, rightZ = 0f, rules = rules)
    assertTrue(farLeft.leftGain > farLeft.rightGain)
    assertTrue(farLeft.applyLowpass)
    assertTrue(farLeft.attenuation < closeRight.attenuation)

    val beyondMax = AudioRuleMath.computePositionalMix(200f, 0f, 0f, rightX = 1f, rightZ = 0f, rules = rules)
    assertEquals(0f, beyondMax.attenuation, 0.0001f)

    // Soft-knee compressor attenuates loud peaks and leaves quiet signals untouched
    val comp = CompressorConfig(thresholdDb = -12f, kneeDb = 24f, ratio = 6f)
    assertEquals(1f, AudioRuleMath.computeCompressorGainLinear(0.01f, comp), 0.001f)
    assertTrue(AudioRuleMath.computeCompressorGainLinear(0.95f, comp) < 0.65f)
  }

  @Test
  fun playerFootstepsSyncAlternatingLeftRightToWalkCycleAndDefaultIsDaylight() {
    val world = com.example.game.world.WorldBuilder.buildKeyBayside()
    val sim = com.example.game.state.GameSimulation(world)
    assertEquals(com.example.game.state.TimeOfDayPreset.DAYLIGHT, sim.timePreset)

    val steps = mutableListOf<Boolean>()
    sim.resetToSpawn()
    sim.isPlaying = true
    sim.onPlayerFootstepAudio = { _, _, _, isLeft, _, _, _, _ -> steps += isLeft }

    // Walk forward steadily for ~2.5s so multiple foot plants trigger
    sim.input.moveY = 1f
    sim.input.sprintHeld = true
    repeat(150) {
      sim.step(1f / 60f)
    }
    assertTrue("Expected multiple synchronized footsteps while running, got ${steps.size}", steps.size >= 4)
    for (i in 1 until steps.size) {
      assertTrue("Footsteps should alternate left/right on each stride strike", steps[i] != steps[i - 1])
    }

    // Stop moving — zero extra phantom footsteps should fire
    val countAfterStop = steps.size
    sim.input.moveY = 0f
    sim.input.sprintHeld = false
    repeat(30) {
      sim.step(1f / 60f)
    }
    assertEquals("No extra footsteps should fire after stopping", countAfterStop, steps.size)
  }
}

