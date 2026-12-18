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
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural percussion synthesizer generating realistic acoustic buffers (44.1 kHz, 16-bit mono)
 * with A/B stroke variants (hand back-and-forth), granular seed physics, multi-partial metallic
 * modeling, clean transient-preserving peak normalization, and SoundPool playback with random pitch rate.
 */
class ProceduralPercussionEngine(private val context: Context) {

  internal enum class StrokeVariant(val suffix: String) {
    A("a"),
    B("b"),
  }

  companion object {
    private const val TAG = "SonajaAudio"
    const val SAMPLE_RATE = 44100
    private const val MAX_STREAMS = 16
    private const val TARGET_PEAK_RATIO = 0.90f
    private const val TWO_PI = 2.0 * PI

    internal fun wavFileName(instrument: PercussionInstrument, variant: StrokeVariant): String {
      val base =
        when (instrument) {
          PercussionInstrument.PANDERETA_TAPAS -> "pandereta"
          PercussionInstrument.MARACA -> "maraca"
          PercussionInstrument.CASCABEL -> "cascabel"
          PercussionInstrument.CHUCHO -> "chucho"
          PercussionInstrument.SONAJERO_NAVIDENO -> "sonajero"
        }
      return "${base}_${variant.suffix}.wav"
    }

    internal fun synthesizeInstrument(
      instrument: PercussionInstrument,
      variant: StrokeVariant = StrokeVariant.A,
    ): ShortArray {
      val rawSamples =
        when (instrument) {
          PercussionInstrument.PANDERETA_TAPAS -> renderPanderetaTapas(variant)
          PercussionInstrument.MARACA -> renderMaraca(variant)
          PercussionInstrument.CASCABEL -> renderCascabel(variant)
          PercussionInstrument.CHUCHO -> renderChucho(variant)
          PercussionInstrument.SONAJERO_NAVIDENO -> renderSonajeroNavideno(variant)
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
        .putInt(16)
        .putShort(1.toShort())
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
     * 1. Pandereta de tapas (~160 ms):
     * - Crisp 2 ms initial metallic "clack" transient
     * - 7 inharmonic metallic partials (2400–7800 Hz) slightly detuned with amplitude beating
     * - 3 irregular micro-rebounds at ~22 ms, ~48 ms, and ~75 ms simulating loose flattened bottle caps
     */
    private fun renderPanderetaTapas(variant: StrokeVariant): FloatArray {
      val durationSec = 0.160
      val sampleCount = (SAMPLE_RATE * durationSec).toInt()
      val out = FloatArray(sampleCount)
      val isA = variant == StrokeVariant.A
      val rng = Random(if (isA) 1011 else 1029)

      val hpTransient = BiquadFilter.highPass(SAMPLE_RATE.toDouble(), cutoffHz = 2800.0, q = 0.85)
      val bpClack = BiquadFilter.bandPass(SAMPLE_RATE.toDouble(), centerHz = 4400.0, q = 1.2)

      // 7 inharmonic metallic partials (2400–7800 Hz) with slight A/B pitch & phase offsets
      val pitchShift = if (isA) 1.0 else 1.016
      val partials =
        doubleArrayOf(
          2460.0 * pitchShift,
          3190.0 * pitchShift,
          3875.0 * pitchShift,
          4710.0 * pitchShift,
          5560.0 * pitchShift,
          6580.0 * pitchShift,
          7540.0 * pitchShift,
        )
      val partialAmps = doubleArrayOf(0.24, 0.21, 0.19, 0.17, 0.15, 0.12, 0.10)
      val partialDecays = doubleArrayOf(30.0, 34.0, 38.0, 42.0, 48.0, 54.0, 62.0)
      val beatFreqs = doubleArrayOf(14.0, 21.0, 17.5, 29.0, 24.0, 33.0, 19.0)
      val phaseOffsets = DoubleArray(partials.size) { rng.nextDouble() * TWO_PI }

      // 3 irregular micro-rebounds (around 22 ms, 48 ms, 75 ms)
      val rebounds =
        if (isA) {
          doubleArrayOf(0.022, 0.048, 0.075)
        } else {
          doubleArrayOf(0.024, 0.045, 0.078)
        }
      val reboundGains =
        if (isA) {
          doubleArrayOf(0.68, 0.46, 0.28)
        } else {
          doubleArrayOf(0.62, 0.50, 0.31)
        }

      for (i in 0 until sampleCount) {
        val t = i.toDouble() / SAMPLE_RATE
        val white = rng.nextDouble() * 2.0 - 1.0

        // Dry metallic "clack" transient in the first 2 ms
        val clackEnv =
          if (t < 0.004) {
            val attack = (t / 0.0003).coerceAtMost(1.0)
            attack * exp(-t * 1450.0)
          } else {
            0.0
          }
        val initialClack =
          (hpTransient.process(white) * 0.65 + bpClack.process(white) * 0.55) * clackEnv * 1.45

        // Sum 7 detuned metallic partials for main hit
        var metallicSum = 0.0
        for (p in partials.indices) {
          val beat = 0.72 + 0.28 * cos(TWO_PI * beatFreqs[p] * t + phaseOffsets[p])
          val env = exp(-t * partialDecays[p])
          metallicSum +=
            sin(TWO_PI * partials[p] * t + phaseOffsets[p]) * partialAmps[p] * env * beat
        }

        // Add 3 irregular loose bottle-cap micro-rebounds
        var reboundSum = 0.0
        for (r in rebounds.indices) {
          val rt = rebounds[r]
          if (t >= rt) {
            val dt = t - rt
            val rAttack = (dt / 0.0009).coerceAtMost(1.0)
            val rNoise = hpTransient.process(white) * exp(-dt * 120.0) * 0.32
            var rMetal = 0.0
            for (p in partials.indices) {
              val detunedFreq = partials[p] * (1.0 + 0.012 * (r + 1))
              val beat = 0.70 + 0.30 * cos(TWO_PI * (beatFreqs[p] + r * 5.0) * dt)
              rMetal +=
                sin(TWO_PI * detunedFreq * dt + r * 1.3 + phaseOffsets[p]) *
                  partialAmps[p] *
                  exp(-dt * (partialDecays[p] * 0.92)) *
                  beat
            }
            reboundSum += (rMetal * 0.85 + rNoise) * rAttack * reboundGains[r]
          }
        }

        val attackRamp = (t / 0.0006).coerceAtMost(1.0)
        val sample = initialClack + (metallicSum + reboundSum) * attackRamp
        out[i] = if (sample.isFinite()) sample.toFloat() else 0f
      }
      return out
    }

    /**
     * 2. Maraca (~90 ms):
     * - Granular synthesis: 48–56 rapid micro-impulses (3500–6500 Hz) distributed along an
     *   acceleration/deceleration curve representing fine seeds sliding and striking the shell
     * - Plus a dry totumo/gourd shell resonance around ~750 Hz
     */
    private fun renderMaraca(variant: StrokeVariant): FloatArray {
      val durationSec = 0.090
      val sampleCount = (SAMPLE_RATE * durationSec).toInt()
      val grainSignal = DoubleArray(sampleCount)
      val isA = variant == StrokeVariant.A
      val rng = Random(if (isA) 2021 else 2047)

      val grainCount = if (isA) 54 else 48
      val sweepDuration = if (isA) 0.068 else 0.072

      // Generate granular rain of short micro-impulses with acceleration & deceleration curve
      for (g in 0 until grainCount) {
        val u = (g + rng.nextDouble() * 0.85) / grainCount.toDouble()
        // Skewed cluster curve: grains accelerate tightly into the core, then decelerate
        val timeNorm = 0.12 * u + 0.88 * (u * u * (1.25 - 0.25 * u))
        val grainStartSec = 0.001 + timeNorm * sweepDuration
        val startIdx = (grainStartSec * SAMPLE_RATE).toInt().coerceIn(0, sampleCount - 1)

        // Acceleration & deceleration amplitude envelope peaking around u = 0.35
        val gestureEnv = sin(PI * u.coerceIn(0.05, 0.98)).pow(1.35) * (1.15 - 0.45 * u)
        val grainAmp = (0.35 + rng.nextDouble() * 0.65) * gestureEnv
        val grainLenSamples = ((0.0007 + rng.nextDouble() * 0.0014) * SAMPLE_RATE).toInt().coerceAtLeast(12)
        val grainFreq = 3600.0 + rng.nextDouble() * 2800.0 // 3600–6400 Hz
        val polarity = if (rng.nextBoolean()) 1.0 else -1.0

        for (k in 0 until grainLenSamples) {
          val idx = startIdx + k
          if (idx >= sampleCount) break
          val kt = k.toDouble() / SAMPLE_RATE
          val win = sin(PI * k.toDouble() / grainLenSamples)
          val impulse = polarity * win * (0.55 * sin(TWO_PI * grainFreq * kt) + 0.45 * (rng.nextDouble() * 2.0 - 1.0))
          grainSignal[idx] += impulse * grainAmp
        }
      }

      val bpSeedsLow = BiquadFilter.bandPass(SAMPLE_RATE.toDouble(), centerHz = 4150.0, q = 1.4)
      val bpSeedsHigh = BiquadFilter.bandPass(SAMPLE_RATE.toDouble(), centerHz = 5750.0, q = 1.6)
      val hpClean = BiquadFilter.highPass(SAMPLE_RATE.toDouble(), cutoffHz = 3400.0, q = 0.75)

      val totumoImpactTime = if (isA) 0.014 else 0.018
      val totumoFreq = if (isA) 750.0 else 732.0
      val out = FloatArray(sampleCount)

      for (i in 0 until sampleCount) {
        val t = i.toDouble() / SAMPLE_RATE
        val rawGrain = grainSignal[i]
        val seedLayer =
          bpSeedsLow.process(rawGrain) * 0.55 +
            bpSeedsHigh.process(rawGrain) * 0.65 +
            hpClean.process(rawGrain) * 0.25

        // Subtle dry shell/totumo body thud resonating at ~750 Hz
        val shellThud =
          if (t >= totumoImpactTime) {
            val dt = t - totumoImpactTime
            val attack = (dt / 0.0012).coerceAtMost(1.0)
            sin(TWO_PI * totumoFreq * dt) * attack * exp(-dt * 92.0) * 0.24
          } else {
            0.0
          }

        val sample = seedLayer + shellThud
        out[i] = if (sample.isFinite()) sample.toFloat() else 0f
      }
      return out
    }

    /**
     * 3. Cascabel (~225 ms):
     * - Fine metallic striker impact
     * - 6 small-bell resonant frequencies (3100–6400 Hz)
     * - Rapid amplitude modulation (tremolo) mimicking the internal sphere bouncing inside the bell
     */
    private fun renderCascabel(variant: StrokeVariant): FloatArray {
      val durationSec = 0.225
      val sampleCount = (SAMPLE_RATE * durationSec).toInt()
      val out = FloatArray(sampleCount)
      val isA = variant == StrokeVariant.A
      val rng = Random(if (isA) 3031 else 3067)

      val hpStriker = BiquadFilter.highPass(SAMPLE_RATE.toDouble(), cutoffHz = 4600.0, q = 0.85)

      val pitchShift = if (isA) 1.0 else 0.986
      val bellFreqs =
        doubleArrayOf(
          3180.0 * pitchShift,
          3790.0 * pitchShift,
          4360.0 * pitchShift,
          5040.0 * pitchShift,
          5680.0 * pitchShift,
          6320.0 * pitchShift,
        )
      val bellAmps = doubleArrayOf(0.32, 0.28, 0.24, 0.20, 0.16, 0.13)
      val bellDecays = doubleArrayOf(11.5, 13.0, 14.5, 16.5, 19.0, 22.0)
      val phases = DoubleArray(bellFreqs.size) { rng.nextDouble() * TWO_PI }

      // Rapid sphere-bounce tremolo rates (two subtle layered rates for organic bounce)
      val tremFreq1 = if (isA) 26.0 else 23.5
      val tremFreq2 = if (isA) 41.0 else 37.0

      for (i in 0 until sampleCount) {
        val t = i.toDouble() / SAMPLE_RATE
        val white = rng.nextDouble() * 2.0 - 1.0

        // Fine metallic striker impact
        val strikerClick = hpStriker.process(white) * exp(-t * 480.0) * 0.42
        val attack = (t / 0.0008).coerceAtMost(1.0)

        // Rapid tremolo simulating the internal sphere bouncing inside the bell housing
        val tremDepth = 0.34 * exp(-t * 5.0)
        val tremolo =
          1.0 -
            tremDepth *
              (0.55 * (0.5 - 0.5 * cos(TWO_PI * tremFreq1 * t)) +
                0.45 * (0.5 - 0.5 * cos(TWO_PI * tremFreq2 * t + 0.9)))

        var bellSum = 0.0
        for (b in bellFreqs.indices) {
          val microFm = 0.45 * exp(-t * 20.0) * sin(TWO_PI * (140.0 + b * 35.0) * t)
          bellSum +=
            sin(TWO_PI * bellFreqs[b] * t + phases[b] + microFm) *
              bellAmps[b] *
              exp(-t * bellDecays[b])
        }

        val sample = bellSum * attack * tremolo + strikerClick
        out[i] = if (sample.isFinite()) sample.toFloat() else 0f
      }
      return out
    }

    /**
     * 4. Chucho / Guadua (~190 ms):
     * - Granular synthesis: 36–46 coarser, spaced micro-impulses across a 190 ms drag
     *   with acceleration/deceleration curve
     * - Filtered through resonant bamboo/wood tube peaks at 550 Hz, 1150 Hz, and 1850 Hz
     */
    private fun renderChucho(variant: StrokeVariant): FloatArray {
      val durationSec = 0.190
      val sampleCount = (SAMPLE_RATE * durationSec).toInt()
      val grainSignal = DoubleArray(sampleCount)
      val isA = variant == StrokeVariant.A
      val rng = Random(if (isA) 4041 else 4089)

      val grainCount = if (isA) 42 else 38
      val sweepDuration = 0.165

      for (g in 0 until grainCount) {
        val u = (g + rng.nextDouble() * 0.75) / grainCount.toDouble()
        // Smooth S-curve spacing: seeds accelerate mid-tube then space out as they settle
        val timeNorm = u * u * (3.0 - 2.0 * u) * 0.55 + u * 0.45
        val grainStartSec = 0.004 + timeNorm * sweepDuration
        val startIdx = (grainStartSec * SAMPLE_RATE).toInt().coerceIn(0, sampleCount - 1)

        val gestureEnv = sin(PI * u.coerceIn(0.06, 0.96)).pow(1.1)
        val grainAmp = (0.40 + rng.nextDouble() * 0.60) * gestureEnv
        // Coarser, slightly longer wood-hit grain (1.4–3.2 ms)
        val grainLenSamples = ((0.0014 + rng.nextDouble() * 0.0018) * SAMPLE_RATE).toInt().coerceAtLeast(24)
        val grainPitch = 700.0 + rng.nextDouble() * 1150.0
        val polarity = if (rng.nextBoolean()) 1.0 else -1.0

        for (k in 0 until grainLenSamples) {
          val idx = startIdx + k
          if (idx >= sampleCount) break
          val kt = k.toDouble() / SAMPLE_RATE
          val win = sin(PI * k.toDouble() / grainLenSamples)
          val coarseBody = 0.62 * sin(TWO_PI * grainPitch * kt) + 0.38 * (rng.nextDouble() * 2.0 - 1.0)
          grainSignal[idx] += polarity * win * coarseBody * grainAmp
        }
      }

      // Hollow bamboo/guadua tube formant resonators: 550 Hz, 1150 Hz, 1850 Hz
      val tubeRes1 = BiquadFilter.bandPass(SAMPLE_RATE.toDouble(), centerHz = 550.0, q = 4.2)
      val tubeRes2 = BiquadFilter.bandPass(SAMPLE_RATE.toDouble(), centerHz = 1150.0, q = 3.6)
      val tubeRes3 = BiquadFilter.bandPass(SAMPLE_RATE.toDouble(), centerHz = 1850.0, q = 3.1)
      val woodyDry = BiquadFilter.bandPass(SAMPLE_RATE.toDouble(), centerHz = 1450.0, q = 1.1)

      val out = FloatArray(sampleCount)
      for (i in 0 until sampleCount) {
        val dry = grainSignal[i]
        val sample =
          tubeRes1.process(dry) * 0.58 +
            tubeRes2.process(dry) * 0.72 +
            tubeRes3.process(dry) * 0.52 +
            woodyDry.process(dry) * 0.32
        out[i] = if (sample.isFinite()) sample.toFloat() else 0f
      }
      return out
    }

    /**
     * 5. Sonajero navideño (~195 ms):
     * Hybrid combination of granular maraca seeds + realistic 6-partial tremolo sleigh bell.
     */
    private fun renderSonajeroNavideno(variant: StrokeVariant): FloatArray {
      val durationSec = 0.195
      val sampleCount = (SAMPLE_RATE * durationSec).toInt()
      val maracaSamples = renderMaraca(variant)
      val bellSamples = renderCascabel(variant)
      val out = FloatArray(sampleCount)

      for (i in 0 until sampleCount) {
        val m = if (i < maracaSamples.size) maracaSamples[i].toDouble() else 0.0
        val b = if (i < bellSamples.size) bellSamples[i].toDouble() else 0.0
        val sample = m * 0.62 + b * 0.75
        out[i] = if (sample.isFinite()) sample.toFloat() else 0f
      }
      return out
    }

    /**
     * Clean linear peak normalization to ~90% of [Short.MAX_VALUE] (~29,490), preserving
     * full transient dynamics without nonlinear tanh clipping.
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

      val linearScale = if (rawPeak > 1e-6f) TARGET_PEAK_RATIO / rawPeak else 1f
      val pcm = ShortArray(samples.size)
      val fadeSamples = (SAMPLE_RATE * 0.003).toInt().coerceAtMost(samples.size)
      val fadeStart = samples.size - fadeSamples

      for (i in samples.indices) {
        val clean = if (samples[i].isFinite()) samples[i] else 0f
        var scaled = clean * linearScale
        if (i >= fadeStart && fadeSamples > 0) {
          val fadeFactor = (samples.size - i).toFloat() / fadeSamples.toFloat()
          scaled *= fadeFactor
        }
        val clamped =
          (scaled * Short.MAX_VALUE)
            .toInt()
            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
        pcm[i] = clamped.toShort()
      }
      return pcm
    }
  }

  private val soundIdsA: EnumMap<PercussionInstrument, Int> =
    EnumMap(PercussionInstrument::class.java)
  private val soundIdsB: EnumMap<PercussionInstrument, Int> =
    EnumMap(PercussionInstrument::class.java)
  private val useVariantBNext: EnumMap<PercussionInstrument, AtomicBoolean> =
    EnumMap(PercussionInstrument::class.java)

  private val loadedSampleIds = ConcurrentHashMap<Int, Boolean>()
  private val loadedCount = AtomicInteger(0)
  private val isInitialized = AtomicBoolean(false)
  private val isReleased = AtomicBoolean(false)
  private val initLock = Any()
  private val playbackRng = Random(System.nanoTime())

  @Volatile
  private var soundPool: SoundPool? = null

  /**
   * Synthesizes A/B variants for all 5 instruments, writes 10 valid 44-byte RIFF/WAVE files
   * into [Context.getCacheDir], and loads them into [SoundPool].
   */
  fun initialize() {
    if (isInitialized.get() || isReleased.get()) return
    synchronized(initLock) {
      if (isInitialized.get() || isReleased.get()) return

      val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
      val currentVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: -1
      val maxVol = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: -1
      val totalExpectedSamples = PercussionInstrument.entries.size * 2
      Log.d(
        TAG,
        "Inicializando SoundPool (A/B) en cacheDir=${context.cacheDir.absolutePath} (STREAM_MUSIC=$currentVol/$maxVol)",
      )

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
          Log.d(TAG, "Sample cargado: sampleId=$sampleId ($totalLoaded/$totalExpectedSamples)")
          if (totalLoaded >= totalExpectedSamples) {
            Log.d(TAG, "SoundPool listo: las $totalExpectedSamples variantes A/B están listas para sonar")
          }
        } else {
          Log.e(TAG, "Error cargando sampleId=$sampleId en SoundPool, status=$status")
        }
      }

      PercussionInstrument.entries.forEach { instrument ->
        useVariantBNext[instrument] = AtomicBoolean(false)

        StrokeVariant.entries.forEach { variant ->
          val pcmShorts = synthesizeInstrument(instrument, variant)
          var peak = 0
          for (s in pcmShorts) {
            val a = abs(s.toInt())
            if (a > peak) peak = a
          }

          val wavFile = File(context.cacheDir, wavFileName(instrument, variant))
          writeWavFile(wavFile, pcmShorts)

          val soundId = pool.load(wavFile.absolutePath, 1)
          if (variant == StrokeVariant.A) {
            soundIdsA[instrument] = soundId
          } else {
            soundIdsB[instrument] = soundId
          }

          Log.d(
            TAG,
            "WAV generado ${instrument.name}[${variant.suffix}]: file=${wavFile.name}, bytes=${wavFile.length()}, samples=${pcmShorts.size}, peak=$peak/${Short.MAX_VALUE}, soundId=$soundId",
          )
        }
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

    val toggle = useVariantBNext[instrument]
    val useB = toggle?.let { flag ->
      val current = flag.get()
      flag.set(!current)
      current
    } ?: false

    val primaryId = if (useB) soundIdsB[instrument] else soundIdsA[instrument]
    val fallbackId = if (useB) soundIdsA[instrument] else soundIdsB[instrument]
    val soundId =
      when {
        primaryId != null && loadedSampleIds[primaryId] == true -> primaryId
        fallbackId != null && loadedSampleIds[fallbackId] == true -> fallbackId
        else -> {
          Log.d(TAG, "play(${instrument.name}) omitido: variantes aún cargando en SoundPool")
          return
        }
      }

    val clampedVolume = volume.coerceIn(0.25f, 1.0f)
    val pitchRate = 0.94f + playbackRng.nextFloat() * 0.12f
    val streamId = pool.play(soundId, clampedVolume, clampedVolume, 1, 0, pitchRate)
    Log.d(
      TAG,
      "Disparo ${instrument.name}[${if (useB) "B" else "A"}]: soundId=$soundId, vol=$clampedVolume, rate=${"%.3f".format(pitchRate)}, streamId=$streamId",
    )
  }

  fun release() {
    if (isReleased.getAndSet(true)) return
    synchronized(initLock) {
      soundPool?.release()
      soundPool = null
      soundIdsA.clear()
      soundIdsB.clear()
      useVariantBNext.clear()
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
