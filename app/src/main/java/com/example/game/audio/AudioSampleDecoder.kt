package com.example.game.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.Build
import android.util.Log
import java.io.Closeable
import java.io.File
import java.nio.ByteOrder

data class DecodedAudioSample(
  val samples: FloatArray,
  val sampleRate: Int,
  val durationSec: Float,
)

/**
 * Decodes bundled .mp3/.mpeg audio files via MediaExtractor + a reusable software-preferred
 * MediaCodec session into mono FloatArray PCM buffers at the target mixer sample rate.
 * Reusing one decoder avoids MediaResourceManager reclamation errors on emulators and low-end
 * devices. Missing or corrupted files are safely skipped.
 */
object AudioSampleDecoder {
  private const val TAG = "ViceAudioDecoder"
  private val SEARCH_DIRS = listOf("", "sounds", "audio", "aistudio")
  private val decodeLock = Any()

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

  /**
   * Reusable decoder session that keeps at most one software-only MediaCodec alive across a batch
   * of assets, eliminating repeated codec allocation/teardown churn against MediaResourceManager.
   */
  class Session : Closeable {
    private var codec: MediaCodec? = null
    private var codecMime: String? = null

    fun decodeAsset(
      context: Context,
      assetPath: String,
      targetSampleRate: Int,
    ): DecodedAudioSample? =
      synchronized(decodeLock) {
        var attempt = 0
        while (attempt < 2) {
          attempt++
          val result = decodeAssetInternal(context, assetPath, targetSampleRate)
          if (result.status != DecodeStatus.RETRY_CODEC) {
            return result.sample
          }
          releaseCodec()
          try {
            Thread.sleep(60)
          } catch (_: InterruptedException) {
            return null
          }
        }
        null
      }

    private fun acquireCodec(mime: String): MediaCodec {
      val existing = codec
      if (existing != null && codecMime == mime) {
        runCatching { existing.reset() }
          .onSuccess { return existing }
        releaseCodec()
      } else if (existing != null) {
        releaseCodec()
      }
      val created = createSoftwarePreferredDecoder(mime)
      codec = created
      codecMime = mime
      return created
    }

    private fun releaseCodec() {
      val c = codec
      codec = null
      codecMime = null
      if (c != null) {
        runCatching { c.stop() }
        runCatching { c.release() }
      }
    }

    override fun close() {
      synchronized(decodeLock) {
        releaseCodec()
      }
    }

    private enum class DecodeStatus {
      OK,
      SKIP,
      RETRY_CODEC,
    }

    private data class DecodeAttemptResult(
      val status: DecodeStatus,
      val sample: DecodedAudioSample? = null,
    )

    private fun decodeAssetInternal(
      context: Context,
      assetPath: String,
      targetSampleRate: Int,
    ): DecodeAttemptResult {
      var tempFile: File? = null
      val extractor = MediaExtractor()
      var activeCodec: MediaCodec? = null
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
          return DecodeAttemptResult(DecodeStatus.SKIP)
        }
        extractor.selectTrack(audioTrackIdx)
        val mime = format.getString(MediaFormat.KEY_MIME) ?: return DecodeAttemptResult(DecodeStatus.SKIP)
        var srcSampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
        var channelCount = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)

        activeCodec = acquireCodec(mime)
        activeCodec.configure(format, null, null, 0)
        activeCodec.start()

        val bufferInfo = MediaCodec.BufferInfo()
        val monoChunks = ArrayList<FloatArray>(32)
        var totalMonoFrames = 0
        var sawInputEos = false
        var sawOutputEos = false
        var idleAfterEos = 0
        val maxIdleAfterEos = 30
        val timeoutUs = 10_000L
        val maxFramesCap = srcSampleRate * 120 // safety cap: max 120 seconds per asset

        while (!sawOutputEos && totalMonoFrames < maxFramesCap) {
          if (!sawInputEos) {
            val inIdx = activeCodec.dequeueInputBuffer(timeoutUs)
            if (inIdx >= 0) {
              val inBuf = activeCodec.getInputBuffer(inIdx)
              if (inBuf != null) {
                val sampleSize = extractor.readSampleData(inBuf, 0)
                if (sampleSize < 0) {
                  activeCodec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                  sawInputEos = true
                } else {
                  val ptsUs = extractor.sampleTime.coerceAtLeast(0L)
                  activeCodec.queueInputBuffer(inIdx, 0, sampleSize, ptsUs, 0)
                  extractor.advance()
                }
              }
            }
          }

          val outIdx = activeCodec.dequeueOutputBuffer(bufferInfo, timeoutUs)
          when {
            outIdx >= 0 -> {
              idleAfterEos = 0
              if (bufferInfo.size > 0) {
                val outBuf = activeCodec.getOutputBuffer(outIdx)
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
              activeCodec.releaseOutputBuffer(outIdx, false)
              if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                sawOutputEos = true
              }
            }
            outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
              idleAfterEos = 0
              val outFmt = activeCodec.outputFormat
              if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                srcSampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
              }
              if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                channelCount = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
              }
            }
            outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
              if (sawInputEos && ++idleAfterEos >= maxIdleAfterEos) {
                break
              }
            }
          }
        }

        runCatching { activeCodec.stop() }

        if (totalMonoFrames == 0) return DecodeAttemptResult(DecodeStatus.SKIP)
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
        return DecodeAttemptResult(
          status = DecodeStatus.OK,
          sample =
            DecodedAudioSample(
              samples = resampled,
              sampleRate = targetSampleRate,
              durationSec = durationSec,
            ),
        )
      } catch (ce: MediaCodec.CodecException) {
        val reclaimed = ce.errorCode == MediaCodec.CodecException.ERROR_RECLAIMED
        Log.w(TAG, "CodecException decoding $assetPath (reclaimed=$reclaimed): ${ce.diagnosticInfo}")
        releaseCodec()
        return DecodeAttemptResult(if (reclaimed || ce.isTransient) DecodeStatus.RETRY_CODEC else DecodeStatus.SKIP)
      } catch (ise: IllegalStateException) {
        // Happens if the resource manager released the codec asynchronously between calls
        Log.w(TAG, "Codec released/invalid decoding $assetPath: ${ise.message}")
        releaseCodec()
        return DecodeAttemptResult(DecodeStatus.RETRY_CODEC)
      } catch (t: Throwable) {
        Log.w(TAG, "Skipping audio asset $assetPath: ${t.message}")
        releaseCodec()
        return DecodeAttemptResult(DecodeStatus.SKIP)
      } finally {
        runCatching { extractor.release() }
        runCatching { tempFile?.delete() }
      }
    }
  }

  fun decodeAsset(
    context: Context,
    assetPath: String,
    targetSampleRate: Int,
  ): DecodedAudioSample? =
    Session().use { session ->
      session.decodeAsset(context, assetPath, targetSampleRate)
    }

  private fun createSoftwarePreferredDecoder(mime: String): MediaCodec {
    val softwareName =
      runCatching {
        val infos = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
        infos.firstOrNull { info ->
          !info.isEncoder &&
            info.supportedTypes.any { it.equals(mime, ignoreCase = true) } &&
            isSoftwareCodec(info)
        }?.name
      }.getOrNull()
    return if (softwareName != null) {
      runCatching { MediaCodec.createByCodecName(softwareName) }
        .getOrElse { MediaCodec.createDecoderByType(mime) }
    } else {
      MediaCodec.createDecoderByType(mime)
    }
  }

  private fun isSoftwareCodec(info: android.media.MediaCodecInfo): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      if (info.isSoftwareOnly) return true
    }
    val lower = info.name.lowercase()
    return lower.startsWith("c2.android.") || lower.startsWith("omx.google.") || lower.contains(".sw.")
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
