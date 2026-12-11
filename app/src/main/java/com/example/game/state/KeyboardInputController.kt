package com.example.game.state

import android.view.KeyEvent
import kotlin.math.hypot

/**
 * Translates physical keyboard events (PC / Emulator / Chromebook / Bluetooth keyboard) into
 * [GameSimulation] walking and vehicle driving controls:
 * - `WASD` / Arrow keys: move on foot, or gas / reverse / steer when driving
 * - `E` / `Enter`: enter nearby vehicle/boat or exit current vehicle/boat
 * - `Space`: jump on foot, or brake/handbrake while driving
 * - `Shift`: sprint on foot, or Nitro boost while driving
 */
class KeyboardInputController {
  private val heldMovementKeys = HashSet<Int>()
  private var keyboardDrivingMovement = false
  private var keyboardDrivingVehicle = false
  private var keyboardBrakingVehicle = false
  private var keyboardBoostingVehicle = false

  val hasActiveKeyboardInput: Boolean
    get() =
      heldMovementKeys.isNotEmpty() ||
        keyboardDrivingMovement ||
        keyboardDrivingVehicle ||
        keyboardBrakingVehicle ||
        keyboardBoostingVehicle

  fun onKeyDown(
    sim: GameSimulation?,
    keyCode: Int,
    repeatCount: Int = 0,
    onHudRefresh: (() -> Unit)? = null,
  ): Boolean {
    if (sim == null || !sim.isPlaying || sim.isPaused || sim.isGunShopOpen || sim.isBagOpen) {
      if (hasActiveKeyboardInput) {
        clear(sim)
      }
      return false
    }

    val isInteractKey =
      keyCode == KeyEvent.KEYCODE_E ||
        keyCode == KeyEvent.KEYCODE_ENTER ||
        keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
    if (isInteractKey) {
      if (repeatCount == 0 && sim.dropPhase == DropPhase.GROUND && !sim.isPlayerKnockedDown) {
        sim.toggleEnterExitVehicleOrBoat()
        val nowInCraft = sim.activeVehicle != null || sim.activeBoat != null
        if (!nowInCraft) {
          if (keyboardBrakingVehicle) {
            sim.input.handbrakeHeld = false
            keyboardBrakingVehicle = false
          }
          if (keyboardBoostingVehicle) {
            sim.input.boostHeld = false
            keyboardBoostingVehicle = false
          }
          heldMovementKeys.remove(KeyEvent.KEYCODE_SPACE)
        } else {
          val shiftHeld =
            heldMovementKeys.contains(KeyEvent.KEYCODE_SHIFT_LEFT) ||
              heldMovementKeys.contains(KeyEvent.KEYCODE_SHIFT_RIGHT)
          if (shiftHeld && sim.activeVehicle != null) {
            keyboardBoostingVehicle = true
            sim.input.boostHeld = true
          }
        }
        applyHeldKeysToSimulation(sim)
        onHudRefresh?.invoke()
      }
      return true
    }

    if (repeatCount == 0 && sim.dropPhase == DropPhase.GROUND && !sim.isPlayerKnockedDown) {
      when (keyCode) {
        KeyEvent.KEYCODE_1 -> {
          sim.equipWeaponSlot(0)
          onHudRefresh?.invoke()
          return true
        }
        KeyEvent.KEYCODE_2 -> {
          sim.equipWeaponSlot(1)
          onHudRefresh?.invoke()
          return true
        }
        KeyEvent.KEYCODE_3 -> {
          sim.equipWeaponSlot(2)
          onHudRefresh?.invoke()
          return true
        }
        KeyEvent.KEYCODE_Q -> {
          sim.swapPrimarySecondaryWeapons()
          onHudRefresh?.invoke()
          return true
        }
      }
    }

    val isDirectionalKey = isMovementDirectionKey(keyCode)
    val isShiftKey = keyCode == KeyEvent.KEYCODE_SHIFT_LEFT || keyCode == KeyEvent.KEYCODE_SHIFT_RIGHT
    val isSpaceKey = keyCode == KeyEvent.KEYCODE_SPACE

    if (!isDirectionalKey && !isShiftKey && !isSpaceKey) {
      return false
    }

    val inCraft = sim.activeVehicle != null || sim.activeBoat != null
    if (isSpaceKey) {
      if (inCraft) {
        heldMovementKeys.add(keyCode)
        keyboardBrakingVehicle = true
        sim.input.handbrakeHeld = true
      } else if (repeatCount == 0) {
        sim.input.jumpQueued = true
      }
    }
    if (isShiftKey) {
      heldMovementKeys.add(keyCode)
      sim.input.sprintHeld = true
      if (sim.activeVehicle != null) {
        keyboardBoostingVehicle = true
        sim.input.boostHeld = true
      }
    }
    if (isDirectionalKey) {
      heldMovementKeys.add(keyCode)
      applyHeldKeysToSimulation(sim)
    }
    return true
  }

  fun onKeyUp(
    sim: GameSimulation?,
    keyCode: Int,
  ): Boolean {
    if (sim == null || !sim.isPlaying || sim.isPaused || sim.isGunShopOpen || sim.isBagOpen) {
      if (hasActiveKeyboardInput) {
        clear(sim)
      }
      return false
    }

    val isInteractKey =
      keyCode == KeyEvent.KEYCODE_E ||
        keyCode == KeyEvent.KEYCODE_ENTER ||
        keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
    if (isInteractKey) {
      return true
    }

    val isDirectionalKey = isMovementDirectionKey(keyCode)
    val isShiftKey = keyCode == KeyEvent.KEYCODE_SHIFT_LEFT || keyCode == KeyEvent.KEYCODE_SHIFT_RIGHT
    val isSpaceKey = keyCode == KeyEvent.KEYCODE_SPACE

    if (!isDirectionalKey && !isShiftKey && !isSpaceKey) {
      return false
    }

    heldMovementKeys.remove(keyCode)
    if (isSpaceKey && keyboardBrakingVehicle) {
      keyboardBrakingVehicle = false
      sim.input.handbrakeHeld = false
    }
    if (isShiftKey) {
      val shiftHeld =
        heldMovementKeys.contains(KeyEvent.KEYCODE_SHIFT_LEFT) ||
          heldMovementKeys.contains(KeyEvent.KEYCODE_SHIFT_RIGHT)
      sim.input.sprintHeld = shiftHeld
      if (keyboardBoostingVehicle) {
        val keepBoost = shiftHeld && sim.activeVehicle != null
        keyboardBoostingVehicle = keepBoost
        sim.input.boostHeld = keepBoost
      }
    }
    if (isDirectionalKey) {
      applyHeldKeysToSimulation(sim)
    }
    return true
  }

  fun clear(sim: GameSimulation?) {
    heldMovementKeys.clear()
    if (sim != null) {
      if (keyboardDrivingMovement) {
        sim.input.moveX = 0f
        sim.input.moveY = 0f
      }
      if (keyboardDrivingVehicle) {
        sim.input.gasHeld = false
        sim.input.brakeHeld = false
        sim.input.steerLeft = false
        sim.input.steerRight = false
      }
      if (keyboardBrakingVehicle) {
        sim.input.handbrakeHeld = false
      }
      if (keyboardBoostingVehicle) {
        sim.input.boostHeld = false
      }
      sim.input.sprintHeld = false
    }
    keyboardDrivingMovement = false
    keyboardDrivingVehicle = false
    keyboardBrakingVehicle = false
    keyboardBoostingVehicle = false
  }

  private fun isMovementDirectionKey(keyCode: Int): Boolean =
    keyCode == KeyEvent.KEYCODE_W ||
      keyCode == KeyEvent.KEYCODE_S ||
      keyCode == KeyEvent.KEYCODE_A ||
      keyCode == KeyEvent.KEYCODE_D ||
      keyCode == KeyEvent.KEYCODE_DPAD_UP ||
      keyCode == KeyEvent.KEYCODE_DPAD_DOWN ||
      keyCode == KeyEvent.KEYCODE_DPAD_LEFT ||
      keyCode == KeyEvent.KEYCODE_DPAD_RIGHT

  private fun applyHeldKeysToSimulation(sim: GameSimulation) {
    val up = heldMovementKeys.contains(KeyEvent.KEYCODE_W) || heldMovementKeys.contains(KeyEvent.KEYCODE_DPAD_UP)
    val down = heldMovementKeys.contains(KeyEvent.KEYCODE_S) || heldMovementKeys.contains(KeyEvent.KEYCODE_DPAD_DOWN)
    val left = heldMovementKeys.contains(KeyEvent.KEYCODE_A) || heldMovementKeys.contains(KeyEvent.KEYCODE_DPAD_LEFT)
    val right = heldMovementKeys.contains(KeyEvent.KEYCODE_D) || heldMovementKeys.contains(KeyEvent.KEYCODE_DPAD_RIGHT)
    val anyDir = up || down || left || right

    if (sim.activeVehicle != null || sim.activeBoat != null) {
      if (anyDir) {
        keyboardDrivingVehicle = true
        sim.input.gasHeld = up
        sim.input.brakeHeld = down
        sim.input.steerLeft = left
        sim.input.steerRight = right
      } else if (keyboardDrivingVehicle) {
        keyboardDrivingVehicle = false
        sim.input.gasHeld = false
        sim.input.brakeHeld = false
        sim.input.steerLeft = false
        sim.input.steerRight = false
      }
      if (keyboardDrivingMovement) {
        keyboardDrivingMovement = false
        sim.input.moveX = 0f
        sim.input.moveY = 0f
      }
      return
    }

    if (anyDir) {
      var mx = (if (right) 1f else 0f) - (if (left) 1f else 0f)
      var my = (if (down) 1f else 0f) - (if (up) 1f else 0f)
      val mag = hypot(mx, my)
      if (mag > 1f) {
        mx /= mag
        my /= mag
      }
      keyboardDrivingMovement = true
      sim.input.moveX = mx
      sim.input.moveY = my
    } else if (keyboardDrivingMovement) {
      keyboardDrivingMovement = false
      sim.input.moveX = 0f
      sim.input.moveY = 0f
    }
  }
}
