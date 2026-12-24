package com.example.game.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.Log
import java.io.File
import java.nio.ByteOrder

data class DecodedAudioSample(
  val samples: FloatArray,
  val sampleRate: Int,
  val durationSec: Float,
)

/**
 * Decodes bundled .mp3/.mpeg audio files via MediaExtractor + MediaCodec into mono FloatArray PCM
 * buffers at the target mixer sample rate. Missing or corrupted files are safely skipped.
 */
object AudioSampleDecoder {
  private const val TAG = "ViceAudioDecoder"
  private val SEARCH_DIRS = listOf("", "sounds", "audio", "aistudio")

  fun loadAudioConfig(context: Context): AudioConfig {
    val candidates = listOf("audio.json", "sounds/audio.json", "audio/audio.json")
    for (path in candidates) {
      val text =
        runCatching {
          context.assets.open(path).bufferedReader().use { it.readText() }
        }.getOrNull()
      if (!text.isNullOrBlank()) {
        return AudioConfig.parse(text)
      }
    }
    return AudioConfig.defaultConfig()
  }

  fun listAllAudioAssetPaths(context: Context): List<String> {
    val found = LinkedHashSet<String>()
    val assets = context.assets
    for (dir in SEARCH_DIRS) {
      val entries = runCatching { assets.list(dir) ?: emptyArray() }.getOrDefault(emptyArray())
      for (name in entries) {
        val full = if (dir.isEmpty()) name else "$dir/$name"
        val ext = name.substringAfterLast('.', "").lowercase()
        if (ext in setOf("mp3", "mpeg", "wav", "ogg", "m4a", "aac")) {
          found += full
        }
      }
    }
    return found.toList()
  }

  fun decodeAsset(
    context: Context,
    assetPath: String,
    targetSampleRate: Int,
  ): DecodedAudioSample? {
    var tempFile: File? = null
    val extractor = MediaExtractor()
    var codec: MediaCodec? = null
    try {
      val fdOpened =
        runCatching {
          context.assets.openFd(assetPath).use { afd ->
            extractor.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
          }
          true
        }.getOrDefault(false)

      if (!fdOpened) {
        // Fallback when asset is compressed inside APK
        tempFile = File.createTempFile("vice_aud_", ".tmp", context.cacheDir)
        context.assets.open(assetPath).use { input ->
          tempFile.outputStream().use { output -> input.copyTo(output) }
        }
        extractor.setDataSource(tempFile.absolutePath)
      }

      var audioTrackIdx = -1
      var format: MediaFormat? = null
      for (i in 0 until extractor.trackCount) {
        val f = extractor.getTrackFormat(i)
        val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
        if (mime.startsWith("audio/")) {
          audioTrackIdx = i
          format = f
          break
        }
      }
      if (audioTrackIdx < 0 || format == null) {
        Log.w(TAG, "No audio track found in $assetPath")
        return null
      }
      extractor.selectTrack(audioTrackIdx)
      val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
      var srcSampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
      var channelCount = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)

      codec = MediaCodec.createDecoderByType(mime)
      codec.configure(format, null, null, 0)
      codec.start()

      val bufferInfo = MediaCodec.BufferInfo()
      val monoChunks = ArrayList<FloatArray>(32)
      var totalMonoFrames = 0
      var sawInputEos = false
      var sawOutputEos = false
      val timeoutUs = 10_000L
      val maxFramesCap = srcSampleRate * 120 // safety cap: max 120 seconds per asset

      while (!sawOutputEos && totalMonoFrames < maxFramesCap) {
        if (!sawInputEos) {
          val inIdx = codec.dequeueInputBuffer(timeoutUs)
          if (inIdx >= 0) {
            val inBuf = codec.getInputBuffer(inIdx)
            if (inBuf != null) {
              val sampleSize = extractor.readSampleData(inBuf, 0)
              if (sampleSize < 0) {
                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                sawInputEos = true
              } else {
                val ptsUs = extractor.sampleTime.coerceAtLeast(0L)
                codec.queueInputBuffer(inIdx, 0, sampleSize, ptsUs, 0)
                extractor.advance()
              }
            }
          }
        }

        val outIdx = codec.dequeueOutputBuffer(bufferInfo, timeoutUs)
        when {
          outIdx >= 0 -> {
            if (bufferInfo.size > 0) {
              val outBuf = codec.getOutputBuffer(outIdx)
              if (outBuf != null) {
                outBuf.position(bufferInfo.offset)
                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                outBuf.order(ByteOrder.LITTLE_ENDIAN)
                val shortCount = bufferInfo.size / 2
                val frames = shortCount / channelCount
                if (frames > 0) {
                  val mono = FloatArray(frames)
                  val invScale = 1f / 32768f
                  val invCh = 1f / channelCount
                  for (f in 0 until frames) {
                    var sum = 0f
                    for (ch in 0 until channelCount) {
                      sum += outBuf.short.toFloat() * invScale
                    }
                    mono[f] = sum * invCh
                  }
                  monoChunks += mono
                  totalMonoFrames += frames
                }
              }
            }
            codec.releaseOutputBuffer(outIdx, false)
            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
              sawOutputEos = true
            }
          }
          outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
            val outFmt = codec.outputFormat
            if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
              srcSampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
            }
            if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
              channelCount = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            }
          }
          outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
            if (sawInputEos) {
              // continue spinning until output EOS
            }
          }
        }
      }

      if (totalMonoFrames == 0) return null
      val merged = FloatArray(totalMonoFrames)
      var offset = 0
      for (chunk in monoChunks) {
        System.arraycopy(chunk, 0, merged, offset, chunk.size)
        offset += chunk.size
      }

      val resampled =
        if (srcSampleRate == targetSampleRate) {
          merged
        } else {
          resampleLinear(merged, srcSampleRate, targetSampleRate)
        }
      val durationSec = resampled.size.toFloat() / targetSampleRate.toFloat()
      return DecodedAudioSample(
        samples = resampled,
        sampleRate = targetSampleRate,
        durationSec = durationSec,
      )
    } catch (t: Throwable) {
      Log.w(TAG, "Skipping audio asset $assetPath: ${t.message}")
      return null
    } finally {
      runCatching { codec?.stop() }
      runCatching { codec?.release() }
      runCatching { extractor.release() }
      runCatching { tempFile?.delete() }
    }
  }

  private fun resampleLinear(
    input: FloatArray,
    srcRate: Int,
    dstRate: Int,
  ): FloatArray {
    if (input.isEmpty() || srcRate <= 0 || dstRate <= 0) return input
    val ratio = srcRate.toDouble() / dstRate.toDouble()
    val outLen = ((input.size / ratio).toInt()).coerceAtLeast(1)
    val out = FloatArray(outLen)
    val maxIdx = input.size - 1
    for (i in 0 until outLen) {
      val srcPos = i * ratio
      val idx = srcPos.toInt().coerceIn(0, maxIdx)
      val nextIdx = (idx + 1).coerceAtMost(maxIdx)
      val frac = (srcPos - idx).toFloat()
      out[i] = input[idx] + (input[nextIdx] - input[idx]) * frac
    }
    return out
  }
}
