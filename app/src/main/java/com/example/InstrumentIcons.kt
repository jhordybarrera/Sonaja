package com.example

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BambooDark
import com.example.ui.theme.BambooSage
import com.example.ui.theme.BerryDeep
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.MidnightDeep
import com.example.ui.theme.MistSilver
import com.example.ui.theme.SnowWhite
import com.example.ui.theme.SoftAmber
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WoodDark
import com.example.ui.theme.WoodWarm
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun InstrumentIllustration(
  instrument: PercussionInstrument,
  modifier: Modifier = Modifier,
) {
  Canvas(
    modifier =
      modifier
        .fillMaxWidth(0.68f)
        .sizeIn(maxWidth = 260.dp, maxHeight = 260.dp)
        .aspectRatio(1f)
  ) {
    when (instrument) {
      PercussionInstrument.PANDERETA_TAPAS -> drawPanderetaTapas()
      PercussionInstrument.MARACA -> drawMaraca()
      PercussionInstrument.CASCABEL -> drawCascabel()
      PercussionInstrument.CHUCHO -> drawChucho()
      PercussionInstrument.SONAJERO_NAVIDENO -> drawSonajeroNavideno()
    }
  }
}

private fun DrawScope.drawPanderetaTapas() {
  val cx = size.width / 2f
  val cy = size.height / 2f
  val radius = size.minDimension * 0.36f
  val rimWidth = size.minDimension * 0.065f

  // Soft ambient glow behind the tambourine
  drawCircle(
    brush =
      Brush.radialGradient(
        colors = listOf(WarmGold.copy(alpha = 0.16f), Color.Transparent),
        center = Offset(cx, cy),
        radius = radius * 1.45f,
      ),
    radius = radius * 1.45f,
    center = Offset(cx, cy),
  )

  // Translucent drumhead membrane
  drawCircle(
    brush =
      Brush.radialGradient(
        colors = listOf(SnowWhite.copy(alpha = 0.10f), SnowWhite.copy(alpha = 0.03f)),
        center = Offset(cx, cy),
        radius = radius,
      ),
    radius = radius,
    center = Offset(cx, cy),
  )

  // Minimalist geometric sunburst lines on drumhead
  for (i in 0 until 6) {
    val angle = i * (PI / 3.0)
    val start = Offset(cx + cos(angle).toFloat() * radius * 0.25f, cy + sin(angle).toFloat() * radius * 0.25f)
    val end = Offset(cx + cos(angle).toFloat() * radius * 0.85f, cy + sin(angle).toFloat() * radius * 0.85f)
    drawLine(
      color = WarmGold.copy(alpha = 0.16f),
      start = start,
      end = end,
      strokeWidth = 1.5.dp.toPx(),
      cap = StrokeCap.Round,
    )
  }

  // Wooden hoop rim
  drawCircle(
    brush =
      Brush.linearGradient(
        colors = listOf(WoodWarm, WoodDark),
        start = Offset(cx - radius, cy - radius),
        end = Offset(cx + radius, cy + radius),
      ),
    radius = radius,
    center = Offset(cx, cy),
    style = Stroke(width = rimWidth),
  )

  // Crimson festive inner pinstripe
  drawCircle(
    color = CrimsonRed.copy(alpha = 0.85f),
    radius = radius - rimWidth * 0.56f,
    center = Offset(cx, cy),
    style = Stroke(width = 2.5.dp.toPx()),
  )

  // 6 flattened bottle-cap jingle pairs around the rim
  val jingleRadius = size.minDimension * 0.068f
  for (i in 0 until 6) {
    val angleDeg = i * 60f - 90f
    val angleRad = angleDeg * (PI / 180.0)
    val jx = cx + cos(angleRad).toFloat() * (radius + rimWidth * 0.12f)
    val jy = cy + sin(angleRad).toFloat() * (radius + rimWidth * 0.12f)

    // Outer bottle cap shadow disc
    drawCircle(
      color = SoftAmber.copy(alpha = 0.88f),
      radius = jingleRadius,
      center = Offset(jx, jy),
    )
    // Inner crimped metallic cap highlight
    drawCircle(
      brush =
        Brush.radialGradient(
          colors = listOf(SnowWhite.copy(alpha = 0.9f), WarmGold),
          center = Offset(jx - jingleRadius * 0.25f, jy - jingleRadius * 0.25f),
          radius = jingleRadius * 1.1f,
        ),
      radius = jingleRadius * 0.72f,
      center = Offset(jx, jy),
    )
    // Center rivet pin
    drawCircle(
      color = MidnightDeep,
      radius = jingleRadius * 0.20f,
      center = Offset(jx, jy),
    )
  }
}

private fun DrawScope.drawMaraca() {
  val cx = size.width / 2f
  val cy = size.height / 2f
  val dim = size.minDimension

  drawCircle(
    brush =
      Brush.radialGradient(
        colors = listOf(CrimsonRed.copy(alpha = 0.18f), Color.Transparent),
        center = Offset(cx, cy),
        radius = dim * 0.48f,
      ),
    radius = dim * 0.48f,
    center = Offset(cx, cy),
  )

  rotate(degrees = -28f, pivot = Offset(cx, cy)) {
    // Wooden handle
    val handleWidth = dim * 0.085f
    val handleHeight = dim * 0.30f
    val handleTop = cy + dim * 0.05f
    drawRoundRect(
      brush =
        Brush.horizontalGradient(
          colors = listOf(WoodDark, WoodWarm, WoodDark),
          startX = cx - handleWidth / 2f,
          endX = cx + handleWidth / 2f,
        ),
      topLeft = Offset(cx - handleWidth / 2f, handleTop),
      size = Size(handleWidth, handleHeight),
      cornerRadius = CornerRadius(handleWidth / 2f, handleWidth / 2f),
    )

    // Golden collar ring
    drawRoundRect(
      color = WarmGold,
      topLeft = Offset(cx - handleWidth * 0.78f, handleTop - dim * 0.02f),
      size = Size(handleWidth * 1.56f, dim * 0.045f),
      cornerRadius = CornerRadius(dim * 0.022f, dim * 0.022f),
    )

    // Gourd head (smooth oval)
    val headWidth = dim * 0.36f
    val headHeight = dim * 0.43f
    val headTop = cy - dim * 0.35f
    val headCenter = Offset(cx, headTop + headHeight / 2f)

    drawOval(
      brush =
        Brush.radialGradient(
          colors = listOf(CrimsonRed, BerryDeep),
          center = Offset(cx - headWidth * 0.18f, headCenter.y - headHeight * 0.18f),
          radius = headHeight * 0.75f,
        ),
      topLeft = Offset(cx - headWidth / 2f, headTop),
      size = Size(headWidth, headHeight),
    )

    // Decorative golden equatorial band
    drawLine(
      color = WarmGold,
      start = Offset(cx - headWidth * 0.47f, headCenter.y),
      end = Offset(cx + headWidth * 0.47f, headCenter.y),
      strokeWidth = dim * 0.036f,
      cap = StrokeCap.Round,
    )

    // Minimalist white geometric seed dots above and below the gold band
    val dotR = dim * 0.015f
    for (offset in listOf(-0.22f, 0f, 0.22f)) {
      drawCircle(
        color = SnowWhite.copy(alpha = 0.85f),
        radius = dotR,
        center = Offset(cx + headWidth * offset, headCenter.y - headHeight * 0.17f),
      )
      drawCircle(
        color = WarmGold.copy(alpha = 0.85f),
        radius = dotR,
        center = Offset(cx + headWidth * offset, headCenter.y + headHeight * 0.17f),
      )
    }

    // Specular highlight arc
    drawArc(
      color = SnowWhite.copy(alpha = 0.28f),
      startAngle = 205f,
      sweepAngle = 55f,
      useCenter = false,
      topLeft = Offset(cx - headWidth * 0.36f, headTop + headHeight * 0.10f),
      size = Size(headWidth * 0.65f, headHeight * 0.65f),
      style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
    )
  }
}

private fun DrawScope.drawCascabel() {
  val cx = size.width / 2f
  val cy = size.height / 2f + size.minDimension * 0.04f
  val dim = size.minDimension
  val bellRadius = dim * 0.28f

  // Warm golden aura
  drawCircle(
    brush =
      Brush.radialGradient(
        colors = listOf(WarmGold.copy(alpha = 0.22f), Color.Transparent),
        center = Offset(cx, cy),
        radius = dim * 0.48f,
      ),
    radius = dim * 0.48f,
    center = Offset(cx, cy),
  )

  // Top hanging ring
  val ringCenterY = cy - bellRadius - dim * 0.032f
  drawCircle(
    color = WarmGold,
    radius = dim * 0.048f,
    center = Offset(cx, ringCenterY),
    style = Stroke(width = dim * 0.022f),
  )

  // Minimalist geometric crimson bow above the bell
  val bowCenter = Offset(cx, ringCenterY - dim * 0.045f)
  val leftLoop =
    Path().apply {
      moveTo(bowCenter.x, bowCenter.y)
      lineTo(bowCenter.x - dim * 0.13f, bowCenter.y - dim * 0.065f)
      lineTo(bowCenter.x - dim * 0.10f, bowCenter.y + dim * 0.045f)
      close()
    }
  val rightLoop =
    Path().apply {
      moveTo(bowCenter.x, bowCenter.y)
      lineTo(bowCenter.x + dim * 0.13f, bowCenter.y - dim * 0.065f)
      lineTo(bowCenter.x + dim * 0.10f, bowCenter.y + dim * 0.045f)
      close()
    }
  drawPath(leftLoop, color = CrimsonRed)
  drawPath(rightLoop, color = CrimsonRed)
  drawCircle(color = BerryDeep, radius = dim * 0.026f, center = bowCenter)

  // Spherical golden sleigh bell body
  drawCircle(
    brush =
      Brush.radialGradient(
        colors = listOf(SnowWhite.copy(alpha = 0.92f), WarmGold, SoftAmber),
        center = Offset(cx - bellRadius * 0.32f, cy - bellRadius * 0.32f),
        radius = bellRadius * 1.45f,
      ),
    radius = bellRadius,
    center = Offset(cx, cy),
  )

  // Equatorial seam ridge
  drawLine(
    color = SoftAmber,
    start = Offset(cx - bellRadius * 1.06f, cy),
    end = Offset(cx + bellRadius * 1.06f, cy),
    strokeWidth = dim * 0.042f,
    cap = StrokeCap.Round,
  )
  drawLine(
    color = WarmGold,
    start = Offset(cx - bellRadius * 1.04f, cy - dim * 0.008f),
    end = Offset(cx + bellRadius * 1.04f, cy - dim * 0.008f),
    strokeWidth = dim * 0.018f,
    cap = StrokeCap.Round,
  )

  // Signature acoustic keyhole slit
  val keyholeCenter = Offset(cx, cy + bellRadius * 0.36f)
  drawCircle(
    color = MidnightDeep,
    radius = bellRadius * 0.17f,
    center = keyholeCenter,
  )
  drawLine(
    color = MidnightDeep,
    start = keyholeCenter,
    end = Offset(cx, cy + bellRadius * 0.98f),
    strokeWidth = bellRadius * 0.14f,
    cap = StrokeCap.Butt,
  )

  // Inner metallic clapper peek
  drawCircle(
    color = WoodDark.copy(alpha = 0.65f),
    radius = bellRadius * 0.08f,
    center = Offset(cx, keyholeCenter.y + bellRadius * 0.04f),
  )
}

private fun DrawScope.drawChucho() {
  val cx = size.width / 2f
  val cy = size.height / 2f
  val dim = size.minDimension

  drawCircle(
    brush =
      Brush.radialGradient(
        colors = listOf(BambooSage.copy(alpha = 0.18f), Color.Transparent),
        center = Offset(cx, cy),
        radius = dim * 0.48f,
      ),
    radius = dim * 0.48f,
    center = Offset(cx, cy),
  )

  rotate(degrees = 32f, pivot = Offset(cx, cy)) {
    val tubeWidth = dim * 0.18f
    val tubeHeight = dim * 0.68f
    val left = cx - tubeWidth / 2f
    val top = cy - tubeHeight / 2f

    // Bamboo / Guadua cylindrical body
    drawRoundRect(
      brush =
        Brush.horizontalGradient(
          colors = listOf(BambooDark, BambooSage, WoodWarm.copy(alpha = 0.85f), BambooDark),
          startX = left,
          endX = left + tubeWidth,
        ),
      topLeft = Offset(left, top),
      size = Size(tubeWidth, tubeHeight),
      cornerRadius = CornerRadius(tubeWidth * 0.38f, tubeWidth * 0.38f),
    )

    // Raised bamboo node rings
    for (nodeRatio in listOf(0.28f, 0.72f)) {
      val ny = top + tubeHeight * nodeRatio
      drawRoundRect(
        color = WoodWarm,
        topLeft = Offset(left - dim * 0.016f, ny - dim * 0.018f),
        size = Size(tubeWidth + dim * 0.032f, dim * 0.036f),
        cornerRadius = CornerRadius(dim * 0.018f, dim * 0.018f),
      )
      drawLine(
        color = WarmGold.copy(alpha = 0.7f),
        start = Offset(left, ny - dim * 0.008f),
        end = Offset(left + tubeWidth, ny - dim * 0.008f),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round,
      )
    }

    // Hollow end cap accent at top
    drawOval(
      color = WoodDark,
      topLeft = Offset(left + tubeWidth * 0.14f, top + dim * 0.014f),
      size = Size(tubeWidth * 0.72f, dim * 0.045f),
    )

    // Minimalist sound perforations / seed motif in center segment
    val dotRadius = dim * 0.013f
    for (row in -2..2) {
      val y = cy + row * dim * 0.042f
      val xOff = if (row % 2 == 0) 0f else tubeWidth * 0.16f
      drawCircle(
        color = WarmGold.copy(alpha = 0.88f),
        radius = dotRadius,
        center = Offset(cx + xOff, y),
      )
      if (row % 2 != 0) {
        drawCircle(
          color = SnowWhite.copy(alpha = 0.75f),
          radius = dotRadius * 0.85f,
          center = Offset(cx - xOff, y),
        )
      }
    }
  }
}

private fun DrawScope.drawSonajeroNavideno() {
  val cx = size.width / 2f
  val cy = size.height / 2f
  val dim = size.minDimension

  drawCircle(
    brush =
      Brush.radialGradient(
        colors = listOf(WarmGold.copy(alpha = 0.20f), CrimsonRed.copy(alpha = 0.08f), Color.Transparent),
        center = Offset(cx, cy),
        radius = dim * 0.50f,
      ),
    radius = dim * 0.50f,
    center = Offset(cx, cy),
  )

  rotate(degrees = -16f, pivot = Offset(cx, cy)) {
    // Festive wooden-crimson handle
    val handleW = dim * 0.075f
    val handleH = dim * 0.30f
    val handleTop = cy + dim * 0.05f

    drawRoundRect(
      brush =
        Brush.verticalGradient(
          colors = listOf(CrimsonRed, BerryDeep, WoodDark),
          startY = handleTop,
          endY = handleTop + handleH,
        ),
      topLeft = Offset(cx - handleW / 2f, handleTop),
      size = Size(handleW, handleH),
      cornerRadius = CornerRadius(handleW / 2f, handleW / 2f),
    )

    // Golden handle pommel & collar
    drawCircle(
      color = WarmGold,
      radius = handleW * 0.65f,
      center = Offset(cx, handleTop + handleH),
    )
    drawRoundRect(
      color = WarmGold,
      topLeft = Offset(cx - handleW * 0.85f, handleTop - dim * 0.015f),
      size = Size(handleW * 1.7f, dim * 0.042f),
      cornerRadius = CornerRadius(dim * 0.02f, dim * 0.02f),
    )

    // Upper golden crown ring
    val crownRadius = dim * 0.175f
    val crownCenter = Offset(cx, handleTop - crownRadius + dim * 0.01f)
    drawCircle(
      color = WarmGold,
      radius = crownRadius,
      center = crownCenter,
      style = Stroke(width = dim * 0.026f, join = StrokeJoin.Round),
    )

    // 3 miniature bells attached to the crown
    val miniBellOffsets =
      listOf(
        Offset(crownCenter.x - crownRadius * 0.92f, crownCenter.y),
        Offset(crownCenter.x, crownCenter.y - crownRadius * 0.95f),
        Offset(crownCenter.x + crownRadius * 0.92f, crownCenter.y),
      )
    val miniBellRadius = dim * 0.068f
    miniBellOffsets.forEachIndexed { idx, pos ->
      val bellColors =
        if (idx == 1) {
          listOf(SnowWhite.copy(alpha = 0.9f), CrimsonRed, BerryDeep)
        } else {
          listOf(SnowWhite.copy(alpha = 0.9f), WarmGold, SoftAmber)
        }
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = bellColors,
            center = Offset(pos.x - miniBellRadius * 0.3f, pos.y - miniBellRadius * 0.3f),
            radius = miniBellRadius * 1.4f,
          ),
        radius = miniBellRadius,
        center = pos,
      )
      drawCircle(
        color = MidnightDeep,
        radius = miniBellRadius * 0.18f,
        center = Offset(pos.x, pos.y + miniBellRadius * 0.38f),
      )
    }

    // Center festive four-point star inside crown
    val starR = dim * 0.055f
    val starPath =
      Path().apply {
        moveTo(crownCenter.x, crownCenter.y - starR)
        lineTo(crownCenter.x + starR * 0.28f, crownCenter.y - starR * 0.28f)
        lineTo(crownCenter.x + starR, crownCenter.y)
        lineTo(crownCenter.x + starR * 0.28f, crownCenter.y + starR * 0.28f)
        lineTo(crownCenter.x, crownCenter.y + starR)
        lineTo(crownCenter.x - starR * 0.28f, crownCenter.y + starR * 0.28f)
        lineTo(crownCenter.x - starR, crownCenter.y)
        lineTo(crownCenter.x - starR * 0.28f, crownCenter.y - starR * 0.28f)
        close()
      }
    drawPath(starPath, color = MistSilver.copy(alpha = 0.92f))
  }
}
