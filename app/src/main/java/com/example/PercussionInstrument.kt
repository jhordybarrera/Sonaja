package com.example

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.BambooSage
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.SoftAmber
import com.example.ui.theme.WarmGold

enum class PercussionInstrument(
  val index: Int,
  @param:StringRes val nameRes: Int,
  @param:StringRes val subtitleRes: Int,
  val primaryAccent: Color,
  val secondaryAccent: Color,
) {
  PANDERETA_TAPAS(
    index = 0,
    nameRes = R.string.instrument_pandereta,
    subtitleRes = R.string.subtitle_pandereta,
    primaryAccent = WarmGold,
    secondaryAccent = CrimsonRed,
  ),
  MARACA(
    index = 1,
    nameRes = R.string.instrument_maraca,
    subtitleRes = R.string.subtitle_maraca,
    primaryAccent = CrimsonRed,
    secondaryAccent = WarmGold,
  ),
  CASCABEL(
    index = 2,
    nameRes = R.string.instrument_cascabel,
    subtitleRes = R.string.subtitle_cascabel,
    primaryAccent = WarmGold,
    secondaryAccent = SoftAmber,
  ),
  CHUCHO(
    index = 3,
    nameRes = R.string.instrument_chucho,
    subtitleRes = R.string.subtitle_chucho,
    primaryAccent = BambooSage,
    secondaryAccent = WarmGold,
  ),
  SONAJERO_NAVIDENO(
    index = 4,
    nameRes = R.string.instrument_sonajero,
    subtitleRes = R.string.subtitle_sonajero,
    primaryAccent = WarmGold,
    secondaryAccent = CrimsonRed,
  );

  companion object {
    fun fromIndex(index: Int): PercussionInstrument =
      entries.getOrElse(index.coerceIn(0, entries.lastIndex)) { PANDERETA_TAPAS }
  }
}
