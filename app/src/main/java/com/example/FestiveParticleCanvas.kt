package com.example

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.ui.theme.BambooSage
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.SnowWhite
import com.example.ui.theme.SoftAmber
import com.example.ui.theme.WarmGold
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private enum class ParticleShape {
  FOUR_POINT_STAR,
  BOKEH_CIRCLE,
  GEOMETRIC_SNOWFLAKE,
}

private data class FestiveParticle(
  var xNormOffset: Float,
  var yNormOffset: Float,
  var vx: Float,
  var vy: Float,
  val baseSizeDp: Float,
  val shape: ParticleShape,
  val color: Color,
  var rotationDeg: Float,
  val angularSpeedDeg: Float,
  val lifetimeSec: Float,
  var ageSec: Float = 0f,
)

private data class ShockwaveRing(
  val color: Color,
  val maxRadiusDp: Float,
  val lifetimeSec: Float = 0.48f,
  var ageSec: Float = 0f,
)

@Stable
class FestiveParticleState {
  private val particles = ArrayList<FestiveParticle>(96)
  private val shockwaves = ArrayList<ShockwaveRing>(8)
  private val rng = Random(System.nanoTime())

  internal var frameTrigger by mutableLongStateOf(0L)
    private set

  internal var hasActiveEffects: Boolean = false
    private set

  fun emitBurst(intensity: Float, primaryAccent: Color, secondaryAccent: Color) {
    val clamped = intensity.coerceIn(0.25f, 1.0f)
    val normForce = ((clamped - 0.25f) / 0.75f).coerceIn(0f, 1f)
    val count = (12 + (normForce * 13f).roundToInt()).coerceIn(12, 25)

    val palette =
      listOf(
        WarmGold,
        SoftAmber,
        CrimsonRed,
        SnowWhite,
        primaryAccent,
        secondaryAccent,
        BambooSage,
      )

    for (i in 0 until count) {
      val angle = rng.nextDouble(0.0, 2.0 * PI)
      val baseSpeed = 180f + normForce * 360f
      val speed = baseSpeed * (0.45f + rng.nextFloat() * 0.85f)
      val shape =
        when (rng.nextInt(10)) {
          0, 1, 2, 3 -> ParticleShape.FOUR_POINT_STAR
          4, 5, 6, 7 -> ParticleShape.BOKEH_CIRCLE
          else -> ParticleShape.GEOMETRIC_SNOWFLAKE
        }
      val color =
        when (shape) {
          ParticleShape.BOKEH_CIRCLE ->
            if (rng.nextFloat() < 0.72f) WarmGold else secondaryAccent
          ParticleShape.GEOMETRIC_SNOWFLAKE ->
            if (rng.nextFloat() < 0.65f) SnowWhite else WarmGold
          ParticleShape.FOUR_POINT_STAR -> palette[rng.nextInt(palette.size)]
        }

      particles.add(
        FestiveParticle(
          xNormOffset = (rng.nextFloat() - 0.5f) * 28f,
          yNormOffset = (rng.nextFloat() - 0.5f) * 28f,
          vx = (cos(angle) * speed).toFloat(),
          vy = (sin(angle) * speed).toFloat() - (60f + normForce * 80f),
          baseSizeDp =
            when (shape) {
              ParticleShape.BOKEH_CIRCLE -> 6f + rng.nextFloat() * 11f
              ParticleShape.FOUR_POINT_STAR -> 7f + rng.nextFloat() * 10f
              ParticleShape.GEOMETRIC_SNOWFLAKE -> 7f + rng.nextFloat() * 9f
            },
          shape = shape,
          color = color,
          rotationDeg = rng.nextFloat() * 360f,
          angularSpeedDeg = (rng.nextFloat() - 0.5f) * 220f,
          lifetimeSec = 0.75f + rng.nextFloat() * 0.55f,
        )
      )
    }

    // Cap active particle count to keep rendering silky smooth under rapid shaking
    if (particles.size > 160) {
      val overflow = particles.size - 160
      particles.subList(0, overflow).clear()
    }

    shockwaves.add(
      ShockwaveRing(
        color = primaryAccent,
        maxRadiusDp = 135f + normForce * 75f,
      )
    )
    if (shockwaves.size > 6) {
      shockwaves.removeAt(0)
    }

    hasActiveEffects = true
    frameTrigger++
  }

  internal fun step(dtSec: Float) {
    val safeDt = dtSec.coerceIn(0.001f, 0.05f)
    val gravityDp = 340f
    val drag = 1f - (1.85f * safeDt).coerceAtMost(0.25f)

    var idx = particles.size - 1
    while (idx >= 0) {
      val p = particles[idx]
      p.ageSec += safeDt
      if (p.ageSec >= p.lifetimeSec) {
        particles.removeAt(idx)
      } else {
        p.vx *= drag
        p.vy = p.vy * drag + gravityDp * safeDt
        p.xNormOffset += p.vx * safeDt
        p.yNormOffset += p.vy * safeDt
        p.rotationDeg += p.angularSpeedDeg * safeDt
      }
      idx--
    }

    var sIdx = shockwaves.size - 1
    while (sIdx >= 0) {
      val ring = shockwaves[sIdx]
      ring.ageSec += safeDt
      if (ring.ageSec >= ring.lifetimeSec) {
        shockwaves.removeAt(sIdx)
      }
      sIdx--
    }

    hasActiveEffects = particles.isNotEmpty() || shockwaves.isNotEmpty()
  }

  internal fun draw(drawScope: DrawScope, centerOrigin: Offset) {
    with(drawScope) {
      val densityScale = density
      for (i in 0 until shockwaves.size) {
        val ring = shockwaves[i]
        val progress = (ring.ageSec / ring.lifetimeSec).coerceIn(0f, 1f)
        val eased = 1f - (1f - progress) * (1f - progress)
        val radiusPx = (36f + ring.maxRadiusDp * eased) * densityScale
        val alpha = (1f - progress) * 0.48f
        drawCircle(
          color = ring.color.copy(alpha = alpha),
          radius = radiusPx,
          center = centerOrigin,
          style = Stroke(width = (2.5f * (1f - progress) + 0.5f) * densityScale),
        )
      }

      for (i in 0 until particles.size) {
        val p = particles[i]
        val progress = (p.ageSec / p.lifetimeSec).coerceIn(0f, 1f)
        val fadeAlpha = (1f - progress * progress).coerceIn(0f, 1f)
        val px = centerOrigin.x + p.xNormOffset * densityScale
        val py = centerOrigin.y + p.yNormOffset * densityScale
        val sizePx = p.baseSizeDp * densityScale * (1f - 0.25f * progress)

        when (p.shape) {
          ParticleShape.BOKEH_CIRCLE -> {
            drawCircle(
              color = p.color.copy(alpha = fadeAlpha * 0.22f),
              radius = sizePx * 1.35f,
              center = Offset(px, py),
            )
            drawCircle(
              color = p.color.copy(alpha = fadeAlpha * 0.72f),
              radius = sizePx * 0.68f,
              center = Offset(px, py),
            )
          }

          ParticleShape.FOUR_POINT_STAR -> {
            drawFourPointStar(
              center = Offset(px, py),
              radius = sizePx,
              rotationDeg = p.rotationDeg,
              color = p.color.copy(alpha = fadeAlpha * 0.92f),
            )
          }

          ParticleShape.GEOMETRIC_SNOWFLAKE -> {
            drawGeometricSnowflake(
              center = Offset(px, py),
              radius = sizePx,
              rotationDeg = p.rotationDeg,
              color = p.color.copy(alpha = fadeAlpha * 0.85f),
              strokeWidth = 1.6f * densityScale,
            )
          }
        }
      }
    }
  }
}

private fun DrawScope.drawFourPointStar(
  center: Offset,
  radius: Float,
  rotationDeg: Float,
  color: Color,
) {
  val inner = radius * 0.26f
  val path =
    Path().apply {
      moveTo(center.x, center.y - radius)
      lineTo(center.x + inner, center.y - inner)
      lineTo(center.x + radius, center.y)
      lineTo(center.x + inner, center.y + inner)
      lineTo(center.x, center.y + radius)
      lineTo(center.x - inner, center.y + inner)
      lineTo(center.x - radius, center.y)
      lineTo(center.x - inner, center.y - inner)
      close()
    }
  rotate(degrees = rotationDeg, pivot = center) {
    drawPath(path = path, color = color)
  }
}

private fun DrawScope.drawGeometricSnowflake(
  center: Offset,
  radius: Float,
  rotationDeg: Float,
  color: Color,
  strokeWidth: Float,
) {
  rotate(degrees = rotationDeg, pivot = center) {
    for (arm in 0 until 3) {
      val angleRad = arm * (PI / 3.0)
      val dx = (cos(angleRad) * radius).toFloat()
      val dy = (sin(angleRad) * radius).toFloat()
      drawLine(
        color = color,
        start = Offset(center.x - dx, center.y - dy),
        end = Offset(center.x + dx, center.y + dy),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round,
      )
    }
    drawCircle(
      color = color,
      radius = radius * 0.22f,
      center = center,
    )
  }
}

@Composable
fun FestiveParticleCanvas(
  state: FestiveParticleState,
  originCenterProvider: () -> Offset?,
  modifier: Modifier = Modifier,
) {
  var drawTick by androidx.compose.runtime.remember { mutableLongStateOf(0L) }

  // Run a single VSYNC-locked frame loop only while particles or shockwaves are alive
  LaunchedEffect(state.frameTrigger) {
    if (!state.hasActiveEffects) return@LaunchedEffect
    var lastFrameNanos = withFrameNanos { it }
    while (state.hasActiveEffects) {
      val nowNanos = withFrameNanos { it }
      val dtSec = (nowNanos - lastFrameNanos) / 1_000_000_000f
      lastFrameNanos = nowNanos
      state.step(dtSec)
      drawTick++
    }
  }

  Canvas(modifier = modifier.fillMaxSize()) {
    // Read drawTick inside Canvas draw phase to invalidate only the draw layer
    @Suppress("UNUSED_EXPRESSION")
    drawTick
    val center = originCenterProvider() ?: Offset(size.width * 0.5f, size.height * 0.45f)
    state.draw(this, center)
  }
}
