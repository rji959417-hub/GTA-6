package com.example.ui.hud

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.gl.JUMP_TWEAK
import com.example.game.gl.JumpBoneOffset
import com.example.game.gl.JumpTweakParams
import com.example.game.gl.JumpTweakStore
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Developer overlay panel for live-tuning additive per-bone jump pose offsets (JUMP_TWEAK).
 * Shown only when DEV_JUMP == true.
 */
@Composable
fun DevJumpPanel(
  onReplayJump: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val clipboard = LocalClipboardManager.current
  var expanded by remember { mutableStateOf(true) }
  var params by remember { mutableStateOf(JumpTweakStore.current) }
  var copiedFlash by remember { mutableStateOf(false) }

  LaunchedEffect(copiedFlash) {
    if (copiedFlash) {
      delay(1400L)
      copiedFlash = false
    }
  }

  fun update(next: JumpTweakParams) {
    params = next
    JumpTweakStore.current = next
  }

  Box(
    modifier = modifier.padding(top = 62.dp, end = 8.dp, bottom = 108.dp),
    contentAlignment = Alignment.TopEnd,
  ) {
    if (!expanded) {
      Surface(
        onClick = { expanded = true },
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
        modifier = Modifier
          .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
          .testTag("dev_jump_expand_button"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Tune,
            contentDescription = "Open Dev Jump panel",
            tint = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = "DEV JUMP",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
      return@Box
    }

    Column(
      modifier = Modifier
        .width(248.dp)
        .heightIn(max = 310.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.84f))
        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
        .padding(8.dp)
        .testTag("dev_jump_panel"),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "DEV JUMP",
          fontSize = 12.sp,
          fontWeight = FontWeight.ExtraBold,
          color = MaterialTheme.colorScheme.primary,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = { update(JUMP_TWEAK) },
            modifier = Modifier.testTag("dev_jump_reset_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = "Reset jump tweak",
              tint = MaterialTheme.colorScheme.onSurface,
            )
          }
          IconButton(
            onClick = { expanded = false },
            modifier = Modifier.testTag("dev_jump_collapse_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = "Collapse Dev Jump panel",
              tint = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Button(
          onClick = onReplayJump,
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("dev_jump_replay_button"),
        ) {
          Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = "Replay jump")
          Spacer(Modifier.width(2.dp))
          Text(text = "Replay", fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Button(
          onClick = {
            clipboard.setText(AnnotatedString(params.formatJsObject()))
            copiedFlash = true
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = if (copiedFlash) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
          ),
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("dev_jump_copy_button"),
        ) {
          Icon(imageVector = Icons.Filled.ContentCopy, contentDescription = "Copy JUMP_TWEAK")
          Spacer(Modifier.width(2.dp))
          Text(
            text = if (copiedFlash) "Copied!" else "Copy",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
          )
        }
      }

      Spacer(Modifier.height(4.dp))

      AnimatedVisibility(visible = true) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          JumpAxisRow(
            label = "LeftArm.z",
            value = params.leftArm.z,
            tag = "left_arm_z",
            onValueChange = { update(params.copy(leftArm = JumpBoneOffset(z = it))) },
          )
          JumpAxisRow(
            label = "RightArm.z",
            value = params.rightArm.z,
            tag = "right_arm_z",
            onValueChange = { update(params.copy(rightArm = JumpBoneOffset(z = it))) },
          )
          JumpAxisRow(
            label = "LeftForeArm.x",
            value = params.leftForeArm.x,
            tag = "left_forearm_x",
            onValueChange = { update(params.copy(leftForeArm = JumpBoneOffset(x = it))) },
          )
          JumpAxisRow(
            label = "RightForeArm.x",
            value = params.rightForeArm.x,
            tag = "right_forearm_x",
            onValueChange = { update(params.copy(rightForeArm = JumpBoneOffset(x = it))) },
          )
          JumpAxisRow(
            label = "LeftUpLeg.x",
            value = params.leftUpLeg.x,
            tag = "left_upleg_x",
            onValueChange = { update(params.copy(leftUpLeg = JumpBoneOffset(x = it))) },
          )
          JumpAxisRow(
            label = "RightUpLeg.x",
            value = params.rightUpLeg.x,
            tag = "right_upleg_x",
            onValueChange = { update(params.copy(rightUpLeg = JumpBoneOffset(x = it))) },
          )
          JumpAxisRow(
            label = "LeftLeg.x",
            value = params.leftLeg.x,
            tag = "left_leg_x",
            onValueChange = { update(params.copy(leftLeg = JumpBoneOffset(x = it))) },
          )
          JumpAxisRow(
            label = "RightLeg.x",
            value = params.rightLeg.x,
            tag = "right_leg_x",
            onValueChange = { update(params.copy(rightLeg = JumpBoneOffset(x = it))) },
          )
        }
      }
    }
  }
}

@Composable
private fun JumpAxisRow(
  label: String,
  value: Float,
  tag: String,
  onValueChange: (Float) -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = label,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.weight(1f),
      )
      Text(
        text = "${value.roundToInt()}°",
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
      )
      IconButton(
        onClick = { onValueChange(-value) },
        modifier = Modifier.testTag("dev_jump_flip_$tag"),
      ) {
        Icon(
          imageVector = Icons.Filled.SwapHoriz,
          contentDescription = "Flip sign for $label",
          tint = MaterialTheme.colorScheme.secondary,
        )
      }
    }
    Slider(
      value = value.coerceIn(-90f, 90f),
      onValueChange = { onValueChange(it.roundToInt().toFloat()) },
      valueRange = -90f..90f,
      colors = SliderDefaults.colors(
        thumbColor = MaterialTheme.colorScheme.primary,
        activeTrackColor = MaterialTheme.colorScheme.primary,
      ),
      modifier = Modifier
        .fillMaxWidth()
        .height(28.dp)
        .testTag("dev_jump_slider_$tag"),
    )
  }
}
