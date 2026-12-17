package com.example

import android.content.ComponentName
import android.content.Context
import android.content.pm.ActivityInfo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("NS Arena", appName)
  }

  @Test
  fun `main activity enforces sensor landscape orientation`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val info =
      context.packageManager.getActivityInfo(ComponentName(context, MainActivity::class.java), 0)
    assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, info.screenOrientation)

    val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
    assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, activity.requestedOrientation)
  }

  @Test
  fun `livery painter paints NS Arena and Indian National Flag on airplane and cars`() {
    val af1Src = android.graphics.Bitmap.createBitmap(512, 512, android.graphics.Bitmap.Config.ARGB_8888)
    af1Src.eraseColor(0xFFE6E6E6.toInt())
    val af1Out = com.example.game.gl.LiveryTexturePainter.customizeAirForceOneBitmap(af1Src, 0)
    assertEquals(1024, af1Out.width)
    assertEquals(1024, af1Out.height)
    // Tail Indian flag (UV V-flipped so Saffron appears near bottom of flag rect in Bitmap pixels)
    val flagCenterX = (af1Out.width * 0.345f).toInt()
    val flagSaffronCheck =
      (0 until 4).any { dy ->
        val py = (af1Out.height * 0.365f).toInt() + dy
        af1Out.getPixel(flagCenterX, py) == 0xFFFF9933.toInt()
      }
    org.junit.Assert.assertTrue("Airplane tail flag must contain Saffron #FF9933", flagSaffronCheck)
    val flagGreenCheck =
      (0 until 4).any { dy ->
        val py = (af1Out.height * 0.255f).toInt() + dy
        af1Out.getPixel(flagCenterX, py) == 0xFF138808.toInt()
      }
    org.junit.Assert.assertTrue("Airplane tail flag must contain India Green #138808", flagGreenCheck)

    val gtrSrc = android.graphics.Bitmap.createBitmap(512, 512, android.graphics.Bitmap.Config.ARGB_8888)
    val gtrOut =
      com.example.game.gl.LiveryTexturePainter.customizeVehicleBitmap(
        "2011_nissan_gt-r_gt1_sumo_power_gt_21.glb",
        14,
        gtrSrc,
      )
    org.junit.Assert.assertFalse(gtrOut.isRecycled)

    val divoBadgeSrc = android.graphics.Bitmap.createBitmap(256, 256, android.graphics.Bitmap.Config.ARGB_8888)
    val divoBadgeOut =
      com.example.game.gl.LiveryTexturePainter.customizeVehicleBitmap("2019_bugatti_divo.glb", 6, divoBadgeSrc)
    org.junit.Assert.assertFalse(divoBadgeOut.isRecycled)

    val divoPlateSrc = android.graphics.Bitmap.createBitmap(256, 128, android.graphics.Bitmap.Config.ARGB_8888)
    val divoPlateOut =
      com.example.game.gl.LiveryTexturePainter.customizeVehicleBitmap("2019_bugatti_divo.glb", 19, divoPlateSrc)
    org.junit.Assert.assertFalse(divoPlateOut.isRecycled)

    val hoodFlag = com.example.game.gl.LiveryTexturePainter.createCarIndianFlagBitmap(flipVerticalForBoxSide = false)
    assertEquals(0xFFFF9933.toInt(), hoodFlag.getPixel(hoodFlag.width / 2, hoodFlag.height / 6))
    assertEquals(0xFF138808.toInt(), hoodFlag.getPixel(hoodFlag.width / 2, (hoodFlag.height * 5) / 6))
  }
}
