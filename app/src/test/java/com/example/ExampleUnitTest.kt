package com.example

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ExampleUnitTest {
  @Test
  fun proceduralBuffers_synthesizeExpectedDurationsAndHighPeakAmplitude() {
    val expectedLengths =
      mapOf(
        PercussionInstrument.PANDERETA_TAPAS to (ProceduralPercussionEngine.SAMPLE_RATE * 0.145).toInt(),
        PercussionInstrument.MARACA to (ProceduralPercussionEngine.SAMPLE_RATE * 0.075).toInt(),
        PercussionInstrument.CASCABEL to (ProceduralPercussionEngine.SAMPLE_RATE * 0.220).toInt(),
        PercussionInstrument.CHUCHO to (ProceduralPercussionEngine.SAMPLE_RATE * 0.180).toInt(),
        PercussionInstrument.SONAJERO_NAVIDENO to (ProceduralPercussionEngine.SAMPLE_RATE * 0.190).toInt(),
      )

    PercussionInstrument.entries.forEach { instrument ->
      val buffer = ProceduralPercussionEngine.synthesizeInstrument(instrument)
      assertEquals(expectedLengths[instrument], buffer.size)

      var peak = 0
      var nonZeroCount = 0
      for (sample in buffer) {
        val magnitude = abs(sample.toInt())
        if (magnitude > peak) peak = magnitude
        if (magnitude > 100) nonZeroCount++
      }
      assertTrue("${instrument.name} peak too low: $peak", peak >= 27_800)
      assertTrue("${instrument.name} has too few active samples", nonZeroCount > buffer.size / 4)
    }
  }

  @Test
  fun wavHeader_isValid44ByteRiffPcm16Mono() {
    val dataBytes = 8820
    val header = ProceduralPercussionEngine.createWavHeader(dataBytes)
    assertEquals(44, header.size)

    val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
    val riff = ByteArray(4).also { bb.get(it) }.decodeToString()
    val chunkSize = bb.int
    val wave = ByteArray(4).also { bb.get(it) }.decodeToString()
    val fmt = ByteArray(4).also { bb.get(it) }.decodeToString()
    val subchunk1Size = bb.int
    val audioFormat = bb.short.toInt()
    val channels = bb.short.toInt()
    val sampleRate = bb.int
    val byteRate = bb.int
    val blockAlign = bb.short.toInt()
    val bitsPerSample = bb.short.toInt()
    val data = ByteArray(4).also { bb.get(it) }.decodeToString()
    val subchunk2Size = bb.int

    assertEquals("RIFF", riff)
    assertEquals(36 + dataBytes, chunkSize)
    assertEquals("WAVE", wave)
    assertEquals("fmt ", fmt)
    assertEquals(16, subchunk1Size)
    assertEquals(1, audioFormat)
    assertEquals(1, channels)
    assertEquals(44100, sampleRate)
    assertEquals(88200, byteRate)
    assertEquals(2, blockAlign)
    assertEquals(16, bitsPerSample)
    assertEquals("data", data)
    assertEquals(dataBytes, subchunk2Size)
  }
}
