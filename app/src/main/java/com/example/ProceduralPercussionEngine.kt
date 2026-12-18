package com.example

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.EnumMap
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Procedural percussion engine that synthesizes 16-bit mono PCM buffers (44.1 kHz) in memory,
 * writes valid RIFF/WAVE (.wav) files to [Context.getCacheDir], and plays them with low-latency
 * hardware-mixed polyphony via [SoundPool].
 */
class ProceduralPercussionEngine(private val context: Context) {

  companion object {
    private const val TAG = "SonajaAudio"
    const val SAMPLE_RATE = 44100
    private const val MAX_STREAMS = 16
    private const val TARGET_PEAK_RATIO = 0.90f
    private const val TWO_PI = 2.0 * PI

    internal fun wavFileName(instrument: PercussionInstrument): String =
      when (instrument) {
        PercussionInstrument.PANDERETA_TAPAS -> "pandereta.wav"
        PercussionInstrument.MARACA -> "maraca.wav"
        PercussionInstrument.CASCABEL -> "cascabel.wav"
        PercussionInstrument.CHUCHO -> "chucho.wav"
        PercussionInstrument.SONAJERO_NAVIDENO -> "sonajero.wav"
      }

    internal fun synthesizeInstrument(instrument: PercussionInstrument): ShortArray {
      val rawSamples =
        when (instrument) {
          PercussionInstrument.PANDERETA_TAPAS -> renderPanderetaTapas()
          PercussionInstrument.MARACA -> renderMaraca()
          PercussionInstrument.CASCABEL -> renderCascabel()
          PercussionInstrument.CHUCHO -> renderChucho()
          PercussionInstrument.SONAJERO_NAVIDENO -> renderSonajeroNavideno()
        }
      return normalizeToPcm16(rawSamples)
    }

    internal fun createWavHeader(dataSizeBytes: Int): ByteArray {
      val totalDataLen = 36 + dataSizeBytes
      val channels = 1
      val bitsPerSample = 16
      val byteRate = SAMPLE_RATE * channels * bitsPerSample / 8
      val blockAlign = (channels * bitsPerSample / 8).toShort()

      return ByteBuffer.allocate(44)
        .order(ByteOrder.LITTLE_ENDIAN)
        .put('R'.code.toByte())
        .put('I'.code.toByte())
        .put('F'.code.toByte())
        .put('F'.code.toByte())
        .putInt(totalDataLen)
        .put('W'.code.toByte())
        .put('A'.code.toByte())
        .put('V'.code.toByte())
        .put('E'.code.toByte())
        .put('f'.code.toByte())
        .put('m'.code.toByte())
        .put('t'.code.toByte())
        .put(' '.code.toByte())
        .putInt(16) // PCM subchunk size
        .putShort(1.toShort()) // AudioFormat = 1 (PCM)
        .putShort(channels.toShort())
        .putInt(SAMPLE_RATE)
        .putInt(byteRate)
        .putShort(blockAlign)
        .putShort(bitsPerSample.toShort())
        .put('d'.code.toByte())
        .put('a'.code.toByte())
        .put('t'.code.toByte())
        .put('a'.code.toByte())
        .putInt(dataSizeBytes)
        .array()
    }

    /**
     * 1. Pandereta de tapas (~145 ms):
     * High-pass filtered noise burst + 3 inharmonic metallic partials (2800, 4350, 6100 Hz)
     * with fast exponential decay and a micro-rebound at 35 ms simulating flattened bottle caps.
     */
    private fun renderPanderetaTapas(): FloatArray {
      val durationSec = 0.145
      val sampleCount = (SAMPLE_RATE * durationSec).toInt()
      val out = FloatArray(sampleCount)
      val rng = Random(101)
      val hpNoise = BiquadFilter.highPass(SAMPLE_RATE.toDouble(), cutoffHz = 3400.0, q = 0.78)
      val bpCrisp = BiquadFilter.bandPass(SAMPLE_RATE.toDouble(), centerHz = 5200.0, q = 1.1)

      val reboundTime = 0.035
      for (i in 0 until sampleCount) {
        val t = i.toDouble() / SAMPLE_RATE
        val white = rng.nextDouble() * 2.0 - 1.0
        val filteredNoise = hpNoise.process(white) * 0.65 + bpCrisp.process(white) * 0.45

        val primaryAttack = (t / 0.0015).coerceAtMost(1.0)
        val primaryEnv = primaryAttack * exp(-t * 42.0)

        val reboundEnv =
          if (t >= reboundTime) {
            val dt = t - reboundTime
            val attack = (dt / 0.0015).coerceAtMost(1.0)
            attack * exp(-dt * 34.0) * 0.66
          } else {
            0.0
          }

        val combinedEnv = primaryEnv + reboundEnv

        val metalPrimary =
          (sin(TWO_PI * 2800.0 * t) * 0.42 +
            sin(TWO_PI * 4350.0 * t) * 0.36 +
            sin(TWO_PI * 6100.0 * t) * 0.28) * exp(-t * 36.0)

        val metalRebound =
          if (t >= reboundTime) {
            val dt = t - reboundTime
            (sin(TWO_PI * 2840.0 * dt + 0.7) * 0.40 +
              sin(TWO_PI * 4390.0 * dt + 1.3) * 0.36 +
              sin(TWO_PI * 6180.0 * dt + 2.1) * 0.30) * exp(-dt * 30.0) * 0.62
          } else {
            0.0
          }

        val sample = filteredNoise * combinedEnv * 0.72 + (metalPrimary + metalRebound) * 0.48
        out[i] = if (sample.isFinite()) sample.toFloat() else 0f
      }
      return out
    }

    /**
     * 2. Maraca (~75 ms):
     * Very short, crisp envelope of white noise filtered with a high-frequency bandpass (4000-7000 Hz)
     * to emulate fine seeds hitting the shell.
     */
    private fun renderMaraca(): FloatArray {
      val durationSec = 0.075
      val sampleCount = (SAMPLE_RATE * durationSec).toInt()
      val out = FloatArray(sampleCount)
      val rng = Random(202)
      val bpSeeds = BiquadFilter.bandPass(SAMPLE_RATE.toDouble(), centerHz = 5400.0, q = 1.65)
      val hpAir = BiquadFilter.highPass(SAMPLE_RATE.toDouble(), cutoffHz = 4300.0, q = 0.75)

      for (i in 0 until sampleCount) {
        val t = i.toDouble() / SAMPLE_RATE
        val white = rng.nextDouble() * 2.0 - 1.0
        val seedNoise = bpSeeds.process(white) * 0.75 + hpAir.process(white) * 0.35

        val attack = (t / 0.0022).coerceAtMost(1.0)
        val decay = exp(-t * 68.0)
        val texture = 0.86 + 0.14 * sin(TWO_PI * 190.0 * t)
        val sample = seedNoise * attack * decay * texture
        out[i] = if (sample.isFinite()) sample.toFloat() else 0f
      }
      return out
    }

    /**
     * 3. Cascabel (~220 ms):
     * Mixture of bright FM-modulated sine partials between 3200 Hz and 5800 Hz
     * with a resonant tail and metallic shimmer.
     */
    private fun renderCascabel(): FloatArray {
      val durationSec = 0.220
      val sampleCount = (SAMPLE_RATE * durationSec).toInt()
      val out = FloatArray(sampleCount)
      val rng = Random(303)
      val hpStriker = BiquadFilter.highPass(SAMPLE_RATE.toDouble(), cutoffHz = 4800.0, q = 0.8)

      for (i in 0 until sampleCount) {
        val t = i.toDouble() / SAMPLE_RATE
        val white = rng.nextDouble() * 2.0 - 1.0

        val striker = hpStriker.process(white) * exp(-t * 360.0) * 0.28

        val attack = (t / 0.0012).coerceAtMost(1.0)
        val mod1 = 1.4 * exp(-t * 18.0) * sin(TWO_PI * 195.0 * t)
        val mod2 = 1.1 * exp(-t * 21.0) * sin(TWO_PI * 310.0 * t)
        val mod3 = 0.9 * exp(-t * 24.0) * sin(TWO_PI * 425.0 * t)

        val p1 = sin(TWO_PI * 3360.0 * t + mod1) * exp(-t * 13.5) * 0.45
        val p2 = sin(TWO_PI * 4540.0 * t + mod2) * exp(-t * 15.0) * 0.38
        val p3 = sin(TWO_PI * 5720.0 * t + mod3) * exp(-t * 18.5) * 0.28
        val shimmer = sin(TWO_PI * 3920.0 * t) * exp(-t * 14.0) * 0.22

        val sample = (p1 + p2 + p3 + shimmer) * attack + striker
        out[i] = if (sample.isFinite()) sample.toFloat() else 0f
      }
      return out
    }

    /**
     * 4. Chucho / Guadua (~180 ms):
     * Longer dragged envelope with soft attack and mid-low filtered noise (800-2200 Hz)
     * emulating coarse seeds scraping along bamboo cane walls.
     */
    private fun renderChucho(): FloatArray {
      val durationSec = 0.180
      val sampleCount = (SAMPLE_RATE * durationSec).toInt()
      val out = FloatArray(sampleCount)
      val rng = Random(404)

      val bpCane = BiquadFilter.bandPass(SAMPLE_RATE.toDouble(), centerHz = 1420.0, q = 1.25)
      val bpWood = BiquadFilter.bandPass(SAMPLE_RATE.toDouble(), centerHz = 960.0, q = 2.8)
      var pinkState = 0.0

      for (i in 0 until sampleCount) {
        val t = i.toDouble() / SAMPLE_RATE
        val white = rng.nextDouble() * 2.0 - 1.0
        pinkState = 0.72 * pinkState + 0.28 * white

        val caneBody = bpCane.process(pinkState) * 0.80 + bpWood.process(pinkState) * 0.42

        val normAttack = (t / 0.024).coerceAtMost(1.0)
        val smoothAttack = normAttack * normAttack * (3.0 - 2.0 * normAttack)
        val decay = exp(-(t - 0.020).coerceAtLeast(0.0) * 18.5)
        val scrape = 0.78 + 0.22 * sin(TWO_PI * 72.0 * t)

        val sample = caneBody * smoothAttack * decay * scrape
        out[i] = if (sample.isFinite()) sample.toFloat() else 0f
      }
      return out
    }

    /**
     * 5. Sonajero navideño (~190 ms):
     * Hybrid combination of dry crisp maraca strike + bright sleigh-bell chime.
     */
    private fun renderSonajeroNavideno(): FloatArray {
      val durationSec = 0.190
      val sampleCount = (SAMPLE_RATE * durationSec).toInt()
      val out = FloatArray(sampleCount)
      val rng = Random(505)

      val bpMaraca = BiquadFilter.bandPass(SAMPLE_RATE.toDouble(), centerHz = 5100.0, q = 1.45)
      val hpCrisp = BiquadFilter.highPass(SAMPLE_RATE.toDouble(), cutoffHz = 3900.0, q = 0.75)

      for (i in 0 until sampleCount) {
        val t = i.toDouble() / SAMPLE_RATE
        val white = rng.nextDouble() * 2.0 - 1.0

        val dryAttack = (t / 0.0018).coerceAtMost(1.0)
        val maracaComponent =
          (bpMaraca.process(white) * 0.72 + hpCrisp.process(white) * 0.35) *
            dryAttack *
            exp(-t * 48.0)

        val bellMod = 1.15 * exp(-t * 19.0) * sin(TWO_PI * 260.0 * t)
        val bellComponent =
          (sin(TWO_PI * 3580.0 * t + bellMod) * 0.44 * exp(-t * 16.0) +
            sin(TWO_PI * 4820.0 * t - bellMod * 0.8) * 0.35 * exp(-t * 18.0) +
            sin(TWO_PI * 5840.0 * t) * 0.24 * exp(-t * 21.0)) *
            (t / 0.0012).coerceAtMost(1.0)

        val sample = maracaComponent * 0.65 + bellComponent * 0.55
        out[i] = if (sample.isFinite()) sample.toFloat() else 0f
      }
      return out
    }

    /**
     * Applies gentle soft-clipping before peak normalization so the final peak reliably reaches
     * ~90% of [Short.MAX_VALUE] (~29,490) with zero NaNs and a clean tail fade-out.
     */
    private fun normalizeToPcm16(samples: FloatArray): ShortArray {
      if (samples.isEmpty()) return ShortArray(0)

      var rawPeak = 0f
      for (s in samples) {
        if (s.isFinite()) {
          val absVal = abs(s)
          if (absVal > rawPeak) rawPeak = absVal
        }
      }

      val preGain = if (rawPeak > 1e-6f) 1.35f / rawPeak else 1f
      val saturated = FloatArray(samples.size)
      var satPeak = 0f
      for (i in samples.indices) {
        val clean = if (samples[i].isFinite()) samples[i] else 0f
        val shaped = tanh((clean * preGain).toDouble()).toFloat()
        saturated[i] = shaped
        val absShaped = abs(shaped)
        if (absShaped > satPeak) satPeak = absShaped
      }

      val targetScale = if (satPeak > 1e-6f) TARGET_PEAK_RATIO / satPeak else 1f
      val pcm = ShortArray(samples.size)
      val fadeSamples = (SAMPLE_RATE * 0.003).toInt().coerceAtMost(samples.size)
      val fadeStart = samples.size - fadeSamples

      for (i in saturated.indices) {
        var normalized = saturated[i] * targetScale
        if (i >= fadeStart && fadeSamples > 0) {
          val fadeFactor = (samples.size - i).toFloat() / fadeSamples.toFloat()
          normalized *= fadeFactor
        }
        val clamped =
          (normalized * Short.MAX_VALUE)
            .toInt()
            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
        pcm[i] = clamped.toShort()
      }
      return pcm
    }
  }

  private val soundIds: EnumMap<PercussionInstrument, Int> =
    EnumMap(PercussionInstrument::class.java)
  private val loadedSampleIds = ConcurrentHashMap<Int, Boolean>()
  private val loadedCount = AtomicInteger(0)
  private val isInitialized = AtomicBoolean(false)
  private val isReleased = AtomicBoolean(false)
  private val initLock = Any()

  @Volatile
  private var soundPool: SoundPool? = null

  /**
   * Synthesizes all 5 PCM buffers, writes valid 44-byte RIFF/WAVE files into [Context.getCacheDir],
   * and loads them into [SoundPool] with [AudioAttributes.USAGE_GAME] + [AudioAttributes.CONTENT_TYPE_SONIFICATION].
   * Call from a background I/O thread (`Dispatchers.IO`).
   */
  fun initialize() {
    if (isInitialized.get() || isReleased.get()) return
    synchronized(initLock) {
      if (isInitialized.get() || isReleased.get()) return

      val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
      val currentVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: -1
      val maxVol = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: -1
      Log.d(TAG, "Inicializando SoundPool en cacheDir=${context.cacheDir.absolutePath} (STREAM_MUSIC=$currentVol/$maxVol)")

      val attributes =
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_GAME)
          .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
          .build()

      val pool =
        SoundPool.Builder()
          .setMaxStreams(MAX_STREAMS)
          .setAudioAttributes(attributes)
          .build()

      pool.setOnLoadCompleteListener { _, sampleId, status ->
        if (status == 0) {
          loadedSampleIds[sampleId] = true
          val totalLoaded = loadedCount.incrementAndGet()
          Log.d(TAG, "Sample cargado: sampleId=$sampleId ($totalLoaded/${PercussionInstrument.entries.size})")
          if (totalLoaded >= PercussionInstrument.entries.size) {
            Log.d(TAG, "SoundPool listo: los ${PercussionInstrument.entries.size} instrumentos están listos para sonar")
          }
        } else {
          Log.e(TAG, "Error cargando sampleId=$sampleId en SoundPool, status=$status")
        }
      }

      PercussionInstrument.entries.forEach { instrument ->
        val pcmShorts = synthesizeInstrument(instrument)
        var peak = 0
        for (s in pcmShorts) {
          val a = abs(s.toInt())
          if (a > peak) peak = a
        }

        val wavFile = File(context.cacheDir, wavFileName(instrument))
        writeWavFile(wavFile, pcmShorts)

        val soundId = pool.load(wavFile.absolutePath, 1)
        soundIds[instrument] = soundId
        Log.d(
          TAG,
          "WAV generado ${instrument.name}: file=${wavFile.name}, bytes=${wavFile.length()}, samples=${pcmShorts.size}, peak=$peak/${Short.MAX_VALUE}, soundId=$soundId",
        )
      }

      soundPool = pool
      isInitialized.set(true)
    }
  }

  fun play(instrument: PercussionInstrument, volume: Float = 1.0f) {
    if (isReleased.get()) return
    val pool = soundPool
    if (pool == null || !isInitialized.get()) {
      Log.d(TAG, "play(${instrument.name}) omitido: SoundPool aún inicializando")
      return
    }

    val soundId = soundIds[instrument] ?: return
    val isReady = loadedSampleIds[soundId] == true
    if (!isReady) {
      Log.d(TAG, "play(${instrument.name}) omitido: soundId=$soundId aún cargando en SoundPool")
      return
    }

    val clampedVolume = volume.coerceIn(0.25f, 1.0f)
    val streamId = pool.play(soundId, clampedVolume, clampedVolume, 1, 0, 1.0f)
    Log.d(
      TAG,
      "Disparo ${instrument.name}: soundId=$soundId, vol=$clampedVolume, streamId=$streamId",
    )
  }

  fun release() {
    if (isReleased.getAndSet(true)) return
    synchronized(initLock) {
      soundPool?.release()
      soundPool = null
      soundIds.clear()
      loadedSampleIds.clear()
      Log.d(TAG, "SoundPool liberado")
    }
  }

  private fun writeWavFile(file: File, pcmShorts: ShortArray) {
    val dataSizeBytes = pcmShorts.size * 2
    val header = createWavHeader(dataSizeBytes)
    val pcmBytes = ByteBuffer.allocate(dataSizeBytes).order(ByteOrder.LITTLE_ENDIAN)
    for (sample in pcmShorts) {
      pcmBytes.putShort(sample)
    }
    FileOutputStream(file).use { out ->
      out.write(header)
      out.write(pcmBytes.array())
      out.flush()
    }
  }

  /**
   * Standard RBJ Audio EQ Cookbook 2nd-order Biquad IIR filter with numerical stability guards.
   */
  private class BiquadFilter(
    private val b0: Double,
    private val b1: Double,
    private val b2: Double,
    private val a1: Double,
    private val a2: Double,
  ) {
    private var x1 = 0.0
    private var x2 = 0.0
    private var y1 = 0.0
    private var y2 = 0.0

    fun process(x: Double): Double {
      if (!x.isFinite()) return 0.0
      val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
      if (!y.isFinite()) {
        x1 = 0.0
        x2 = 0.0
        y1 = 0.0
        y2 = 0.0
        return 0.0
      }
      x2 = x1
      x1 = x
      y2 = y1
      y1 = y
      return y
    }

    companion object {
      fun highPass(sampleRate: Double, cutoffHz: Double, q: Double): BiquadFilter {
        val safeCutoff = cutoffHz.coerceIn(20.0, sampleRate * 0.45)
        val safeQ = q.coerceAtLeast(0.1)
        val w0 = TWO_PI * safeCutoff / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * safeQ)
        val a0 = (1.0 + alpha).takeIf { abs(it) > 1e-12 } ?: 1.0
        return BiquadFilter(
          b0 = ((1.0 + cosW0) / 2.0) / a0,
          b1 = (-(1.0 + cosW0)) / a0,
          b2 = ((1.0 + cosW0) / 2.0) / a0,
          a1 = (-2.0 * cosW0) / a0,
          a2 = (1.0 - alpha) / a0,
        )
      }

      fun bandPass(sampleRate: Double, centerHz: Double, q: Double): BiquadFilter {
        val safeCenter = centerHz.coerceIn(20.0, sampleRate * 0.45)
        val safeQ = q.coerceAtLeast(0.1)
        val w0 = TWO_PI * safeCenter / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * safeQ)
        val a0 = (1.0 + alpha).takeIf { abs(it) > 1e-12 } ?: 1.0
        return BiquadFilter(
          b0 = alpha / a0,
          b1 = 0.0,
          b2 = -alpha / a0,
          a1 = (-2.0 * cosW0) / a0,
          a2 = (1.0 - alpha) / a0,
        )
      }
    }
  }
}
