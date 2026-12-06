package com.example

import com.example.game.audio.SoundEngine
import org.junit.Assert.assertEquals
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
  }

  @Test
  fun computeEffectiveBgmVolumeRespectsMuteSettingsAndBackgroundPolicy() {
    assertEquals(0f, SoundEngine.computeEffectiveBgmVolume(60, isMuted = true, appInBackground = false, activeInDeviceBackground = false), 0.0001f)
    assertEquals(0f, SoundEngine.computeEffectiveBgmVolume(60, isMuted = false, appInBackground = true, activeInDeviceBackground = false), 0.0001f)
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
}
