package com.example

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.game.ai.configureAppCheck
import com.example.game.gl.ViceGlRenderer
import com.example.game.state.GameSimulation
import com.example.game.state.ViceGameViewModel
import com.example.ui.hud.ViceHorizonScreen
import com.example.ui.theme.ViceHorizonTheme
import java.util.UUID

private const val LOCAL_PROFILE_PREFS = "vice_local_profile"
private const val KEY_LOCAL_UID = "local_uid"

private fun getOrCreateLocalPlayerUid(context: Context): String {
  val prefs = context.applicationContext.getSharedPreferences(LOCAL_PROFILE_PREFS, Context.MODE_PRIVATE)
  val existing = prefs.getString(KEY_LOCAL_UID, null)?.trim().orEmpty()
  if (existing.isNotEmpty()) return existing
  val created = "local_${UUID.randomUUID().toString().replace("-", "").take(16)}"
  prefs.edit().putString(KEY_LOCAL_UID, created).apply()
  return created
}

class MainActivity : ComponentActivity() {
  private var activeSimulation: GameSimulation? = null
  private var activeRenderer: ViceGlRenderer? = null
  private var hudRefreshCallback: (() -> Unit)? = null
  private var userTouchAudioCallback: (() -> Unit)? = null
  private val keyboardController = com.example.game.state.KeyboardInputController()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    configureAppCheck(this, intent)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      window.attributes =
        window.attributes.apply {
          layoutInDisplayCutoutMode =
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
    )
    window.decorView.post {
      if (isFinishing || isDestroyed) return@post
      runCatching {
        WindowCompat.getInsetsController(window, window.decorView).apply {
          systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
          hide(WindowInsetsCompat.Type.systemBars())
        }
      }
    }
    setContent {
      ViceHorizonTheme {
        val context = LocalContext.current
        val localPrefs = remember(context) {
          context.applicationContext.getSharedPreferences(LOCAL_PROFILE_PREFS, Context.MODE_PRIVATE)
        }
        val localUid = remember(context) { getOrCreateLocalPlayerUid(context) }
        val vm: ViceGameViewModel = viewModel(
          key = localUid,
          factory = viewModelFactory {
            initializer {
              ViceGameViewModel(
                cloudRepository = null,
                currentUserId = localUid,
                initialFirebaseUser = null,
                localPrefs = localPrefs,
                appContext = context.applicationContext,
              )
            }
          },
        )
        val hud by vm.hudState.collectAsStateWithLifecycle()
        val permanentCode by vm.permanentPlayerCode.collectAsStateWithLifecycle()
        SideEffect {
          activeSimulation = vm.simulation
          hudRefreshCallback = { vm.refreshHudFromGlThread() }
          userTouchAudioCallback = { vm.onUserTouch() }
        }
        val renderer = remember(vm, context) {
          ViceGlRenderer(
            sim = vm.simulation,
            onHudTick = { vm.refreshHudFromGlThread() },
            appContext = context.applicationContext,
          ).apply {
            audioLoadProgressProvider = { vm.audioLoadProgress }
            startupSequenceActive = !vm.hasCompletedStartupSequence
            if (vm.hasCompletedStartupSequence) {
              startupPhase = com.example.game.gl.StartupPhase.DONE
            }
          }
        }
        SideEffect {
          activeRenderer = renderer
        }
        val showStartupSequenceState =
          androidx.compose.runtime.remember(vm) {
            androidx.compose.runtime.mutableStateOf(!vm.hasCompletedStartupSequence)
          }

        androidx.compose.runtime.DisposableEffect(vm) {
          val lifecycle = this@MainActivity.lifecycle
          val observer =
            androidx.lifecycle.LifecycleEventObserver { _, event ->
              when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> vm.setAppInBackground(true)
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> vm.setAppInBackground(false)
                else -> Unit
              }
            }
          lifecycle.addObserver(observer)
          onDispose { lifecycle.removeObserver(observer) }
        }

        ViceHorizonScreen(
          sim = vm.simulation,
          renderer = renderer,
          hud = hud,
          voiceManager = vm.voiceChatManager,
          aiAssistant = vm.aiAssistant,
          permanentPlayerCode = permanentCode,
          onStartMatchFromLobby = { vm.startMatchFromLobby() },
          onInvitePeerById = { peerId -> vm.invitePeerById(peerId) },
          onAcceptPeerInvite = { vm.acceptPeerInvite() },
          onDeclinePeerInvite = { vm.declinePeerInvite() },
          onRemoveRemoteSquadMember = { id -> vm.removeRemoteSquadMember(id) },
          onSyncLobbyState = { vm.syncLobbyStateToPeers() },
          onToggleMute = { vm.toggleMute() },
          onUpdateSoundSettings = { musicVol, sfxVol, streakVol, charVoices, myEmoteOnly, activeInBg, masterVol, effectsVol, ambientVol ->
            vm.updateSoundSettings(
              musicVol = musicVol,
              sfxVol = sfxVol,
              streakVol = streakVol,
              characterVoices = charVoices,
              playMyEmoteSoundsOnly = myEmoteOnly,
              activeInBackground = activeInBg,
              masterVol = masterVol,
              effectsVol = effectsVol,
              ambientVol = ambientVol,
            )
          },
          onPlaySoundPreview = { event -> vm.playSoundPreview(event) },
          onHudForceRefresh = { vm.refreshHudFromGlThread() },
          showStartupSequence = showStartupSequenceState.value,
          onStartupSequenceComplete = {
            vm.hasCompletedStartupSequence = true
            showStartupSequenceState.value = false
          },
        )
      }
    }
  }

  override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
    if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
      userTouchAudioCallback?.invoke()
    }
    return super.dispatchTouchEvent(ev)
  }

  override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
    if (keyboardController.onKeyDown(activeSimulation, keyCode, event.repeatCount, hudRefreshCallback)) {
      return true
    }
    return super.onKeyDown(keyCode, event)
  }

  override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
    if (keyboardController.onKeyUp(activeSimulation, keyCode)) {
      return true
    }
    return super.onKeyUp(keyCode, event)
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (!hasFocus) {
      keyboardController.clear(activeSimulation)
    } else {
      window.decorView.post {
        if (isFinishing || isDestroyed) return@post
        runCatching {
          val insets = ViewCompat.getRootWindowInsets(window.decorView)
          if (insets == null || insets.isVisible(WindowInsetsCompat.Type.systemBars())) {
            WindowCompat.getInsetsController(window, window.decorView).apply {
              systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
              hide(WindowInsetsCompat.Type.systemBars())
            }
          }
        }
      }
    }
  }

  override fun onTrimMemory(level: Int) {
    super.onTrimMemory(level)
    @Suppress("DEPRECATION")
    when {
      level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
        level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE -> {
        activeRenderer?.requestMemoryTrim(critical = true)
      }
      level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
        level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE ||
        level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
        activeRenderer?.requestMemoryTrim(critical = false)
      }
    }
  }

  @Deprecated("Deprecated in Java")
  override fun onLowMemory() {
    super.onLowMemory()
    activeRenderer?.requestMemoryTrim(critical = true)
  }

  override fun onDestroy() {
    activeRenderer = null
    activeSimulation = null
    super.onDestroy()
  }
}
