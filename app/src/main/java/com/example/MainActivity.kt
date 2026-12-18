package com.example

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.example.ui.theme.MidnightDeep
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.MistSilver
import com.example.ui.theme.PineShadow
import com.example.ui.theme.SnowWhite
import com.example.ui.theme.SonajaTheme
import com.example.ui.theme.WarmGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.random.Random

class MainActivity : ComponentActivity() {

  companion object {
    private const val PREFS_NAME = "sonaja_prefs"
    private const val KEY_LAST_INSTRUMENT = "last_instrument_index"
  }

  private lateinit var audioEngine: ProceduralPercussionEngine
  private lateinit var prefs: SharedPreferences

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    volumeControlStream = AudioManager.STREAM_MUSIC
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
    )
    configureImmersiveSystemBars()

    prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
    val initialInstrumentIndex =
      prefs.getInt(KEY_LAST_INSTRUMENT, 0).coerceIn(0, PercussionInstrument.entries.lastIndex)

    audioEngine = ProceduralPercussionEngine(applicationContext)
    lifecycleScope.launch(Dispatchers.IO) { audioEngine.initialize() }

    setContent {
      SonajaTheme {
        SonajaStageScreen(
          initialPage = initialInstrumentIndex,
          audioEngine = audioEngine,
          onInstrumentChanged = { index ->
            prefs.edit { putInt(KEY_LAST_INSTRUMENT, index) }
          },
        )
      }
    }
  }

  override fun onDestroy() {
    audioEngine.release()
    super.onDestroy()
  }

  private fun configureImmersiveSystemBars() {
    WindowCompat.setDecorFitsSystemWindows(window, false)
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    controller.systemBarsBehavior =
      WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller.hide(WindowInsetsCompat.Type.statusBars())
  }
}

@Composable
fun SonajaStageScreen(
  initialPage: Int,
  audioEngine: ProceduralPercussionEngine,
  onInstrumentChanged: (Int) -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val hapticFeedback = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()

  val instruments = PercussionInstrument.entries
  val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { instruments.size })
  val currentInstrument = instruments[pagerState.currentPage]
  val currentInstrumentState = rememberUpdatedState(currentInstrument)

  val particleState = remember { FestiveParticleState() }
  val hitScale = remember { Animatable(1f) }
  val hitRotation = remember { Animatable(0f) }
  var tiltDirection by remember { mutableIntStateOf(1) }
  var hasInteracted by remember { mutableStateOf(false) }
  var instrumentOriginCenter by remember { mutableStateOf<Offset?>(null) }

  val ambientStars = remember {
    val rng = Random(2026)
    List(36) {
      Triple(rng.nextFloat(), rng.nextFloat(), 1.2f + rng.nextFloat() * 1.8f)
    }
  }

  val animatedGlowColor by
    animateColorAsState(
      targetValue = currentInstrument.primaryAccent,
      animationSpec = tween(durationMillis = 450),
      label = "instrumentGlow",
    )

  LaunchedEffect(pagerState.currentPage) {
    onInstrumentChanged(pagerState.currentPage)
  }

  fun triggerPercussion(intensity: Float, fromTouch: Boolean) {
    val instrument = currentInstrumentState.value
    val clampedIntensity = intensity.coerceIn(0.25f, 1.0f)

    audioEngine.play(instrument, clampedIntensity)
    particleState.emitBurst(
      intensity = clampedIntensity,
      primaryAccent = instrument.primaryAccent,
      secondaryAccent = instrument.secondaryAccent,
    )
    hasInteracted = true

    if (fromTouch) {
      hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    triggerPercussionVibration(context, clampedIntensity)

    tiltDirection = -tiltDirection
    val targetScale = 1f + 0.14f * clampedIntensity
    val targetRotation = tiltDirection * (6f + 7f * clampedIntensity)

    scope.launch {
      hitScale.snapTo(targetScale)
      hitScale.animateTo(
        targetValue = 1f,
        animationSpec =
          spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
          ),
      )
    }
    scope.launch {
      hitRotation.snapTo(targetRotation)
      hitRotation.animateTo(
        targetValue = 0f,
        animationSpec =
          spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
          ),
      )
    }
  }

  val shakeDetector = remember(context) {
    ShakeDetector(context) { intensity ->
      scope.launch { triggerPercussion(intensity = intensity, fromTouch = false) }
    }
  }

  DisposableEffect(lifecycleOwner, shakeDetector) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> shakeDetector.start()
        Lifecycle.Event.ON_PAUSE -> shakeDetector.stop()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
      shakeDetector.start()
    }
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      shakeDetector.stop()
    }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(MidnightNavy, PineShadow.copy(alpha = 0.92f), MidnightDeep)
          )
        )
        .drawBehind {
          // Subtle ambient radial halo behind instrument center
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(animatedGlowColor.copy(alpha = 0.10f), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.43f),
                radius = size.minDimension * 0.65f,
              ),
            radius = size.minDimension * 0.65f,
            center = Offset(size.width * 0.5f, size.height * 0.43f),
          )
          // Delicate distant winter stars
          ambientStars.forEachIndexed { idx, (xRatio, yRatio, radiusDp) ->
            val alpha = if (idx % 3 == 0) 0.28f else 0.14f
            drawCircle(
              color = SnowWhite.copy(alpha = alpha),
              radius = radiusDp * density,
              center = Offset(size.width * xRatio, size.height * yRatio),
            )
          }
        }
  ) {
    HorizontalPager(
      state = pagerState,
      modifier = Modifier.fillMaxSize().testTag("instrument_pager"),
    ) { pageIndex ->
      val instrument = instruments[pageIndex]
      val instrumentName = stringResource(instrument.nameRes)
      val instrumentSubtitle = stringResource(instrument.subtitleRes)
      val stageCd = stringResource(R.string.cd_instrument_canvas, instrumentName)
      val interactionSource = remember { MutableInteractionSource() }
      val isCurrentPage = pageIndex == pagerState.currentPage

      Box(
        modifier =
          Modifier.fillMaxSize()
            .testTag("instrument_stage_${instrument.index}")
            .semantics { contentDescription = stageCd }
            .clickable(
              interactionSource = interactionSource,
              indication = ripple(bounded = false, color = instrument.primaryAccent.copy(alpha = 0.24f)),
              onClick = { triggerPercussion(intensity = 0.85f, fromTouch = true) },
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Spacer(modifier = Modifier.weight(0.9f))

          Box(
            modifier =
              Modifier.onGloballyPositioned { coords ->
                if (isCurrentPage) {
                  instrumentOriginCenter = coords.boundsInRoot().center
                }
              }
                .graphicsLayer {
                  if (isCurrentPage) {
                    scaleX = hitScale.value
                    scaleY = hitScale.value
                    rotationZ = hitRotation.value
                  }
                },
            contentAlignment = Alignment.Center,
          ) {
            InstrumentIllustration(instrument = instrument)
          }

          Spacer(modifier = Modifier.height(36.dp))

          Text(
            text = instrumentName,
            style = MaterialTheme.typography.displaySmall,
            color = SnowWhite,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("instrument_title"),
          )

          Spacer(modifier = Modifier.height(8.dp))

          Text(
            text = instrumentSubtitle.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = instrument.primaryAccent.copy(alpha = 0.88f),
            textAlign = TextAlign.Center,
          )

          Spacer(modifier = Modifier.height(16.dp))

          Text(
            text = stringResource(R.string.hint_gesture),
            style = MaterialTheme.typography.bodyMedium,
            color = MistSilver.copy(alpha = if (hasInteracted) 0.34f else 0.62f),
            textAlign = TextAlign.Center,
          )

          Spacer(modifier = Modifier.weight(1.1f))
          // Reserve space for the bottom minimalist dot indicator
          Spacer(modifier = Modifier.height(64.dp))
        }
      }
    }

    // Particle burst overlay rendered across the entire screen
    FestiveParticleCanvas(
      state = particleState,
      originCenterProvider = { instrumentOriginCenter },
      modifier = Modifier.fillMaxSize(),
    )

    // Minimalist bottom page dot indicator
    MinimalistPageIndicator(
      instruments = instruments,
      currentPage = pagerState.currentPage,
      onSelectPage = { targetIndex ->
        scope.launch { pagerState.animateScrollToPage(targetIndex) }
      },
      modifier =
        Modifier.align(Alignment.BottomCenter)
          .navigationBarsPadding()
          .padding(bottom = 32.dp),
    )

    val versionWatermark = remember(context) { resolveAppVersionWatermark(context) }
    Text(
      text = versionWatermark,
      style =
        MaterialTheme.typography.labelMedium.copy(
          fontSize = 11.sp,
          letterSpacing = 0.8.sp,
        ),
      color = MistSilver.copy(alpha = 0.28f),
      textAlign = TextAlign.Center,
      modifier =
        Modifier.align(Alignment.BottomCenter)
          .navigationBarsPadding()
          .padding(bottom = 10.dp)
          .testTag("version_watermark"),
    )
  }
}

@Composable
private fun MinimalistPageIndicator(
  instruments: List<PercussionInstrument>,
  currentPage: Int,
  onSelectPage: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    instruments.forEachIndexed { index, instrument ->
      val isSelected = index == currentPage
      val dotWidth by
        animateDpAsState(
          targetValue = if (isSelected) 22.dp else 7.dp,
          animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
          label = "dotWidth",
        )
      val dotColor by
        animateColorAsState(
          targetValue = if (isSelected) WarmGold else MistSilver.copy(alpha = 0.35f),
          animationSpec = tween(durationMillis = 250),
          label = "dotColor",
        )
      val dotCd =
        stringResource(
          R.string.cd_page_indicator,
          index + 1,
          instruments.size,
          stringResource(instrument.nameRes),
        )

      Box(
        modifier =
          Modifier.testTag("page_dot_$index")
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = { onSelectPage(index) })
            .semantics { contentDescription = dotCd }
            .padding(horizontal = 6.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier =
            Modifier.width(dotWidth)
              .height(7.dp)
              .clip(CircleShape)
              .background(dotColor)
        )
      }
    }
  }
}

private fun triggerPercussionVibration(context: Context, intensity: Float) {
  val vibrator: Vibrator =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
      manager?.defaultVibrator ?: return
    } else {
      @Suppress("DEPRECATION")
      context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
    }

  if (!vibrator.hasVibrator()) return

  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    val amplitude = (90 + (intensity * 165f).roundToInt()).coerceIn(1, 255)
    vibrator.vibrate(VibrationEffect.createOneShot(15L, amplitude))
  } else {
    @Suppress("DEPRECATION")
    vibrator.vibrate(15L)
  }
}

private val STORE_INSTALLER_PACKAGES =
  setOf(
    "com.android.vending",
    "com.sec.android.app.samsungapps",
    "com.amazon.venezia",
    "com.huawei.appmarket",
    "com.xiaomi.mipicks",
  )

internal fun resolveAppVersionWatermark(
  context: Context,
  isDebugBuild: Boolean = BuildConfig.DEBUG,
): String {
  val pm = context.packageManager
  val installerPackage =
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        pm.getInstallSourceInfo(context.packageName).installingPackageName
      } else {
        @Suppress("DEPRECATION")
        pm.getInstallerPackageName(context.packageName)
      }
    } catch (_: Exception) {
      null
    }

  val isStoreInstall = !isDebugBuild && installerPackage in STORE_INSTALLER_PACKAGES
  if (!isStoreInstall) {
    return context.getString(R.string.watermark_manual_version)
  }

  val storeVersion =
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0)).versionName
      } else {
        @Suppress("DEPRECATION")
        pm.getPackageInfo(context.packageName, 0).versionName
      }
    } catch (_: Exception) {
      null
    }?.takeIf { it.isNotBlank() } ?: BuildConfig.VERSION_NAME

  return context.getString(R.string.watermark_store_version, storeVersion)
}
