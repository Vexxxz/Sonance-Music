package vex.sonance.app.playback.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt
import timber.log.Timber

/**
 * Offline BPM, beat-grid, key, and mix-point analyzer using classical DSP: decode -> mono PCM ->
 * STFT -> spectral flux onset envelope -> autocorrelation tempo estimate -> comb-filter phase for
 * beat offset, plus energy-envelope intro/outro detection and Krumhansl-Schmuckler chroma key
 * estimation.
 *
 * Beat times of the track are: `firstBeatOffsetMs + k * (60000 / bpm)`.
 */
object BeatAnalyzer {

  data class Result(
    val bpm: Float,
    val firstBeatOffsetMs: Long,
    val confidence: Float,
    val mixInPointMs: Long? = null,
    val mixOutPointMs: Long? = null,
    /** 0=C, 1=C#, ... 11=B. Null when the chroma signal was too weak to call a key. */
    val keyPitchClass: Int? = null,
    val keyIsMinor: Boolean? = null,
  )

  /**
   * @param result null when the (possibly partial) data couldn't be analyzed.
   * @param complete true when the copied bytes are known to be the whole stream — only then is a
   *   failed analysis worth negative-caching.
   */
  class CachedAnalysis(val result: Result?, val complete: Boolean)

  private class MonoPcm(val samples: FloatArray, val sampleRate: Int)

  private data class FetchResult(val bytesCopied: Long, val reachedEnd: Boolean)

  private const val TAG = "BeatAnalyzer"

  private const val FFT_SIZE = 1024
  private const val HOP_SIZE = 512
  private const val MIN_BPM = 60f
  private const val MAX_BPM = 180f

  /** Analysis window: 18s taken from the middle of the track. */
  private const val WINDOW_US = 18_000_000L

  /** Energy-scan windows for dynamic mix points. */
  private const val HEAD_WINDOW_US = 16_000_000L
  private const val TAIL_WINDOW_US = 24_000_000L

  /** Canonical BPM range; octave-fold estimates into it (61.9 -> 123.8, 160 -> 80...). */
  private const val MIN_CANONICAL_BPM = 70f
  private const val MAX_CANONICAL_BPM = 140f
  private const val ENERGY_BLOCK_MS = 500
  private const val MAX_INTRO_SKIP_MS = 20_000L
  private const val MAX_OUTRO_CUT_MS = 45_000L

  /** Hard cap on bytes fetched for analysis. Keeps automix responsive on slow streams. */
  private const val MAX_FETCH_BYTES = 5L * 1024 * 1024
  private const val MIN_ANALYSIS_BYTES = 256 * 1024

  // Krumhansl-Schmuckler key profiles: relative pull of each scale degree on the tonic.
  private val MAJOR_PROFILE =
    floatArrayOf(6.35f, 2.23f, 3.48f, 2.33f, 4.38f, 4.09f, 2.52f, 5.19f, 2.39f, 3.66f, 2.29f, 2.88f)
  private val MINOR_PROFILE =
    floatArrayOf(6.33f, 2.68f, 3.52f, 5.38f, 2.60f, 3.53f, 2.54f, 4.75f, 3.98f, 2.69f, 3.34f, 3.17f)

  fun analyzeUri(
    context: Context,
    uri: Uri,
    shouldCancel: () -> Boolean = { false },
  ): Result? = analyze(shouldCancel) { extractor -> extractor.setDataSource(context, uri, null) }

  /**
   * Fetches the track through the app's playback data-source chain (resolver + caches + network)
   * into a temp file and analyzes that. Cached data is served locally; otherwise this costs one
   * audio download — once per track, results are stored in the DB.
   */
  @UnstableApi
  fun analyzeStream(
    dataSourceFactory: DataSource.Factory,
    mediaId: String,
    tempDir: File,
    shouldCancel: () -> Boolean = { false },
  ): CachedAnalysis? {
    val tempFile = File(tempDir, "beat_${mediaId.hashCode()}.tmp")
    return try {
      val fetch =
        fetchStreamToFile(dataSourceFactory, mediaId, tempFile, shouldCancel) ?: return null
      Timber.tag(TAG)
        .d(
          "Stream fetch for %s: %d bytes, complete=%s",
          mediaId,
          fetch.bytesCopied,
          fetch.reachedEnd,
        )
      if (fetch.bytesCopied < MIN_ANALYSIS_BYTES || shouldCancel()) return null

      val result =
        analyze(shouldCancel) { extractor -> extractor.setDataSource(tempFile.absolutePath) }
      CachedAnalysis(result, fetch.reachedEnd)
    } finally {
      tempFile.delete()
    }
  }

  private fun fetchStreamToFile(
    dataSourceFactory: DataSource.Factory,
    mediaId: String,
    tempFile: File,
    shouldCancel: () -> Boolean,
  ): FetchResult? {
    var copied = 0L
    var reachedEnd = false
    val source = dataSourceFactory.createDataSource()
    try {
      source.open(DataSpec.Builder().setUri(Uri.parse(mediaId)).setKey(mediaId).build())
      FileOutputStream(tempFile).use { out ->
        val buf = ByteArray(64 * 1024)
        while (copied < MAX_FETCH_BYTES) {
          if (shouldCancel()) {
            Timber.tag(TAG).d("Stream fetch for %s cancelled at %d bytes", mediaId, copied)
            return null
          }
          val read = source.read(buf, 0, buf.size)
          if (read == C.RESULT_END_OF_INPUT) {
            reachedEnd = true
            break
          }
          if (shouldCancel()) {
            Timber.tag(TAG).d("Stream fetch for %s cancelled at %d bytes", mediaId, copied)
            return null
          }
          out.write(buf, 0, read)
          copied += read
        }
      }
    } catch (e: Exception) {
      Timber.tag(TAG).d("Stream fetch for %s stopped at %d bytes (%s)", mediaId, copied, e.message)
    } finally {
      runCatching { source.close() }
    }
    return FetchResult(copied, reachedEnd)
  }

  private fun analyze(
    shouldCancel: () -> Boolean = { false },
    setSource: (MediaExtractor) -> Unit,
  ): Result? {
    val extractor = MediaExtractor()
    return try {
      if (shouldCancel()) return null
      setSource(extractor)

      val (trackIndex, format) = selectAudioTrack(extractor) ?: return null
      extractor.selectTrack(trackIndex)

      val durationUs = extractTrackDurationUs(format)
      val windowStartUs = max(0L, durationUs / 2 - WINDOW_US / 2)
      extractor.seekTo(windowStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
      val actualStartUs = max(0L, extractor.sampleTime)

      if (shouldCancel()) return null
      val pcm = decodeMono(extractor, format, WINDOW_US, shouldCancel) ?: return null
      if (pcm.samples.size < FFT_SIZE * 8 || shouldCancel()) return null

      val key = estimateKey(pcm.samples, pcm.sampleRate)
      if (shouldCancel()) return null

      val flux = spectralFlux(pcm.samples)
      val frameRate = pcm.sampleRate.toFloat() / HOP_SIZE
      val (periodFrames, confidence) = estimateTempoPeriod(flux, frameRate) ?: return null
      val phaseFrames = estimateBeatPhase(flux, periodFrames)

      val (bpm, periodMs) = foldToCanonicalBpm(periodFrames, frameRate)
      val firstBeatOffsetMs =
        computeFirstBeatOffsetMs(actualStartUs, phaseFrames, frameRate, periodMs)

      val mixInPointMs =
        detectHeadMixIn(extractor, format, durationUs, firstBeatOffsetMs, periodMs, shouldCancel)
      val mixOutPointMs = detectTailMixOut(extractor, format, durationUs, shouldCancel)

      Result(
        bpm = bpm,
        firstBeatOffsetMs = firstBeatOffsetMs,
        confidence = confidence,
        mixInPointMs = mixInPointMs,
        mixOutPointMs = mixOutPointMs,
        keyPitchClass = key?.first,
        keyIsMinor = key?.second,
      )
    } catch (e: Exception) {
      Timber.tag(TAG).w(e, "Beat analysis failed")
      null
    } finally {
      extractor.release()
    }
  }

  private fun selectAudioTrack(extractor: MediaExtractor): Pair<Int, MediaFormat>? {
    for (i in 0 until extractor.trackCount) {
      val format = extractor.getTrackFormat(i)
      if (format.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
        return i to format
      }
    }
    return null
  }

  private fun extractTrackDurationUs(format: MediaFormat): Long =
    if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION)
    else 0L

  private fun foldToCanonicalBpm(periodFrames: Float, frameRate: Float): Pair<Float, Float> {
    var periodMs = periodFrames / frameRate * 1000f
    var bpm = 60_000f / periodMs
    // Octave-fold into the canonical range: the beat grid stays valid because
    // doubling/halving the period keeps the same phase anchor.
    while (bpm < MIN_CANONICAL_BPM) {
      bpm *= 2f
      periodMs /= 2f
    }
    while (bpm >= MAX_CANONICAL_BPM) {
      bpm /= 2f
      periodMs *= 2f
    }
    return bpm to periodMs
  }

  private fun computeFirstBeatOffsetMs(
    actualStartUs: Long,
    phaseFrames: Float,
    frameRate: Float,
    periodMs: Float,
  ): Long {
    val windowStartMs = actualStartUs / 1000
    val anchorMs = windowStartMs + (phaseFrames / frameRate * 1000f).roundToLong()
    val periodRounded = periodMs.roundToLong()
    // Extrapolate the periodic grid back to the start of the track.
    return (anchorMs % periodRounded + periodRounded) % periodRounded
  }

  /** Head pass: skip low-energy intros so incoming tracks start on the first sustained downbeat. */
  private fun detectHeadMixIn(
    extractor: MediaExtractor,
    format: MediaFormat,
    durationUs: Long,
    firstBeatOffsetMs: Long,
    periodMs: Float,
    shouldCancel: () -> Boolean,
  ): Long? {
    if (durationUs <= HEAD_WINDOW_US) return null
    extractor.seekTo(0, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
    val head = decodeMono(extractor, format, HEAD_WINDOW_US, shouldCancel) ?: return null
    return detectMixIn(energyEnvelope(head.samples, head.sampleRate), firstBeatOffsetMs, periodMs)
  }

  /**
   * Tail pass: detect where the body of the song ends so transitions can start before the outro.
   */
  private fun detectTailMixOut(
    extractor: MediaExtractor,
    format: MediaFormat,
    durationUs: Long,
    shouldCancel: () -> Boolean,
  ): Long? {
    if (durationUs <= TAIL_WINDOW_US) return null
    val tailStartUs = durationUs - TAIL_WINDOW_US
    extractor.seekTo(tailStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
    val tailActualStartMs = max(0L, extractor.sampleTime) / 1000
    val tail = decodeMono(extractor, format, TAIL_WINDOW_US, shouldCancel) ?: return null
    return detectMixOut(
      energyEnvelope(tail.samples, tail.sampleRate),
      tailActualStartMs,
      durationUs / 1000,
    )
  }

  private fun decodeMono(
    extractor: MediaExtractor,
    format: MediaFormat,
    maxDurationUs: Long,
    shouldCancel: () -> Boolean = { false },
  ): MonoPcm? {
    val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
    val codec = MediaCodec.createDecoderByType(mime)
    val chunks = ArrayList<FloatArray>()
    var sampleRate = 0
    var decodedUs = 0L

    try {
      codec.configure(format, null, null, 0)
      codec.start()
      var inputDone = false
      var outputDone = false
      val info = MediaCodec.BufferInfo()

      while (!outputDone && decodedUs < maxDurationUs) {
        if (shouldCancel()) return null
        if (!inputDone) {
          inputDone = feedCodecInput(codec, extractor)
        }

        val outIndex = codec.dequeueOutputBuffer(info, 10_000)
        if (outIndex < 0) continue

        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
        if (info.size > 0) {
          val outFormat = codec.outputFormat
          val channels = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
          sampleRate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
          val mono = decodeOutputBufferToMono(codec.getOutputBuffer(outIndex)!!, info, channels)
          chunks.add(mono)
          decodedUs += mono.size * 1_000_000L / max(1, sampleRate)
        }
        codec.releaseOutputBuffer(outIndex, false)
      }
    } catch (e: Exception) {
      Timber.tag(TAG).w(e, "Decode failed")
      return null
    } finally {
      runCatching { codec.stop() }
      codec.release()
    }

    if (sampleRate == 0 || chunks.isEmpty()) return null
    return MonoPcm(mergeChunks(chunks), sampleRate)
  }

  private fun feedCodecInput(codec: MediaCodec, extractor: MediaExtractor): Boolean {
    val inIndex = codec.dequeueInputBuffer(10_000)
    if (inIndex < 0) return false
    val buffer = codec.getInputBuffer(inIndex)!!
    val size = extractor.readSampleData(buffer, 0)
    return if (size < 0) {
      codec.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
      true
    } else {
      codec.queueInputBuffer(inIndex, 0, size, extractor.sampleTime, 0)
      extractor.advance()
      false
    }
  }

  private fun decodeOutputBufferToMono(
    buffer: java.nio.ByteBuffer,
    info: MediaCodec.BufferInfo,
    channels: Int,
  ): FloatArray {
    buffer.position(info.offset)
    buffer.limit(info.offset + info.size)
    buffer.order(ByteOrder.LITTLE_ENDIAN)
    val shorts = buffer.asShortBuffer()
    val frames = shorts.remaining() / channels
    return FloatArray(frames) { frame ->
      var acc = 0f
      for (c in 0 until channels) {
        acc += shorts.get(frame * channels + c) / 32768f
      }
      acc / channels
    }
  }

  private fun mergeChunks(chunks: List<FloatArray>): FloatArray {
    val samples = FloatArray(chunks.sumOf { it.size })
    var pos = 0
    for (chunk in chunks) {
      chunk.copyInto(samples, pos)
      pos += chunk.size
    }
    return samples
  }

  /** RMS energy per ENERGY_BLOCK_MS block. */
  private fun energyEnvelope(samples: FloatArray, sampleRate: Int): FloatArray {
    val blockSize = (sampleRate * ENERGY_BLOCK_MS / 1000).coerceAtLeast(1)
    val numBlocks = samples.size / blockSize
    return FloatArray(numBlocks) { block ->
      var sum = 0f
      val offset = block * blockSize
      for (i in 0 until blockSize) {
        val sample = samples[offset + i]
        sum += sample * sample
      }
      sqrt(sum / blockSize)
    }
  }

  private fun percentile(values: FloatArray, p: Float): Float {
    if (values.isEmpty()) return 0f
    val sorted = values.sorted()
    return sorted[((sorted.size - 1) * p).roundToInt().coerceIn(0, sorted.size - 1)]
  }

  /**
   * First block where energy reaches and sustains near body level, snapped forward onto the beat
   * grid. Null when the track starts hot (no intro worth skipping).
   */
  private fun detectMixIn(env: FloatArray, firstBeatOffsetMs: Long, periodMs: Float): Long? {
    if (env.size < 8) return null
    val ref = percentile(env, 0.75f)
    if (ref <= 0f) return null

    val candidateBlock =
      (0 until env.size - 4).firstOrNull { i ->
        env[i] >= 0.55f * ref &&
          env[i + 1] >= 0.4f * ref &&
          env[i + 2] >= 0.4f * ref &&
          env[i + 3] >= 0.4f * ref
      } ?: return null

    if (candidateBlock <= 0) return null // starts hot; keep default first-downbeat start

    val candidateMs = candidateBlock.toLong() * ENERGY_BLOCK_MS
    if (candidateMs > MAX_INTRO_SKIP_MS) return null

    // Snap forward to the next downbeat.
    val k = ceil((candidateMs - firstBeatOffsetMs) / periodMs.toDouble()).toLong()
    return (firstBeatOffsetMs + max(0L, k) * periodMs.toDouble()).roundToLong()
  }

  /**
   * Last moment the tail window is still at body loudness; everything after is outro. Null when the
   * track stays loud to the end (no early mix-out warranted).
   */
  private fun detectMixOut(env: FloatArray, windowStartMs: Long, durationMs: Long): Long? {
    if (env.size < 8 || durationMs <= 0) return null
    val ref = percentile(env, 0.75f)
    if (ref <= 0f) return null

    val lastLoudBlock = env.indices.reversed().firstOrNull { env[it] >= 0.5f * ref } ?: return null
    val mixOutMs = windowStartMs + (lastLoudBlock + 1).toLong() * ENERGY_BLOCK_MS

    // Loud almost to the end: nothing to cut.
    if (durationMs - mixOutMs < 3_000) return null
    // Never butcher more than MAX_OUTRO_CUT_MS.
    return max(mixOutMs, durationMs - MAX_OUTRO_CUT_MS)
  }

  private fun createHannWindow(size: Int): FloatArray =
    FloatArray(size) { 0.5f - 0.5f * cos(2.0 * PI * it / size).toFloat() }

  private fun fillWindowedFrame(
    samples: FloatArray,
    offset: Int,
    window: FloatArray,
    re: FloatArray,
    im: FloatArray,
  ) {
    for (i in 0 until FFT_SIZE) {
      re[i] = samples[offset + i] * window[i]
      im[i] = 0f
    }
  }

  /** Half-wave-rectified spectral flux per hop, log-compressed magnitudes. */
  private fun spectralFlux(samples: FloatArray): FloatArray {
    val window = createHannWindow(FFT_SIZE)
    val numFrames = (samples.size - FFT_SIZE) / HOP_SIZE
    val bins = FFT_SIZE / 2
    val flux = FloatArray(numFrames)
    val prevMag = FloatArray(bins)
    val re = FloatArray(FFT_SIZE)
    val im = FloatArray(FFT_SIZE)

    for (frame in 0 until numFrames) {
      fillWindowedFrame(samples, frame * HOP_SIZE, window, re, im)
      fft(re, im)
      var sum = 0f
      for (b in 0 until bins) {
        val mag = ln(1f + 10f * sqrt(re[b] * re[b] + im[b] * im[b]))
        val diff = mag - prevMag[b]
        if (diff > 0) sum += diff
        prevMag[b] = mag
      }
      flux[frame] = sum
    }

    return detrendFlux(flux)
  }

  /** Subtracts local mean so autocorrelation sees onsets rather than slow dynamics. */
  private fun detrendFlux(flux: FloatArray): FloatArray {
    val numFrames = flux.size
    val meanWindow = (0.5f * FFT_SIZE / HOP_SIZE * 8).roundToInt().coerceAtLeast(8)
    return FloatArray(numFrames) { i ->
      val lo = max(0, i - meanWindow)
      val hi = min(numFrames - 1, i + meanWindow)
      var mean = 0f
      for (j in lo..hi) mean += flux[j]
      mean /= hi - lo + 1
      max(0f, flux[i] - mean)
    }
  }

  /**
   * Autocorrelation over the beat-period lag range. Returns (periodInFrames, confidence), favoring
   * candidates whose double period is also supported (down-weights half-period picks).
   */
  private fun estimateTempoPeriod(flux: FloatArray, frameRate: Float): Pair<Float, Float>? {
    val minLag = (frameRate * 60f / MAX_BPM).roundToInt()
    val maxLag = (frameRate * 60f / MIN_BPM).roundToInt()
    if (flux.size < maxLag * 2) return null

    val ac = computeAutocorrelation(flux, minLag, maxLag) ?: return null
    val bestLag = findBestTempoLag(ac, minLag, maxLag)
    if (bestLag < 0) return null

    val refined = refinePeakWithParabola(ac, bestLag, minLag, maxLag)
    val sortedAc = ac.copyOfRange(minLag, maxLag + 1).sorted()
    val median = sortedAc[sortedAc.size / 2]
    val confidence =
      if (ac[bestLag] > 0f) ((ac[bestLag] - median) / ac[bestLag]).coerceIn(0f, 1f) else 0f
    return refined to confidence
  }

  private fun computeAutocorrelation(flux: FloatArray, minLag: Int, maxLag: Int): FloatArray? {
    val ac = FloatArray(maxLag + 1)
    var sumMean = 0f
    for (lag in minLag..maxLag) {
      var sum = 0f
      for (i in 0 until flux.size - lag) sum += flux[i] * flux[i + lag]
      val value = sum / (flux.size - lag)
      ac[lag] = value
      sumMean += value
    }
    val mean = sumMean / (maxLag - minLag + 1)
    return if (mean <= 0f) null else ac
  }

  private fun findBestTempoLag(ac: FloatArray, minLag: Int, maxLag: Int): Int {
    var bestLag = -1
    var bestScore = 0f
    for (lag in minLag..maxLag) {
      if (lag in (minLag + 1) until maxLag && (ac[lag] < ac[lag - 1] || ac[lag] < ac[lag + 1])) {
        continue
      }
      var score = ac[lag]
      // Reward candidates whose 2x lag also correlates (true beat vs half-beat).
      val doubleLag = lag * 2
      if (doubleLag <= maxLag) score += 0.5f * ac[doubleLag]
      if (score > bestScore) {
        bestScore = score
        bestLag = lag
      }
    }
    return bestLag
  }

  private fun refinePeakWithParabola(
    ac: FloatArray,
    bestLag: Int,
    minLag: Int,
    maxLag: Int,
  ): Float {
    if (bestLag !in (minLag + 1) until maxLag) return bestLag.toFloat()
    val y0 = ac[bestLag - 1]
    val y1 = ac[bestLag]
    val y2 = ac[bestLag + 1]
    val denom = y0 - 2 * y1 + y2
    return if (denom != 0f) bestLag + 0.5f * (y0 - y2) / denom else bestLag.toFloat()
  }

  /**
   * Chroma vector (12-bin pitch-class energy) correlated against the Krumhansl-Schmuckler
   * major/minor profiles across all 12 rotations. Returns (pitch class 0=C..11=B, isMinor), or null
   * when there isn't enough tonal energy to call a key (e.g. mostly percussive).
   */
  private fun estimateKey(samples: FloatArray, sampleRate: Int): Pair<Int, Boolean>? {
    if (samples.size < FFT_SIZE * 4) return null
    val hop = FFT_SIZE / 2
    val numFrames = (samples.size - FFT_SIZE) / hop
    if (numFrames < 4) return null

    val window = createHannWindow(FFT_SIZE)
    val chroma = FloatArray(12)
    val re = FloatArray(FFT_SIZE)
    val im = FloatArray(FFT_SIZE)
    val binHz = sampleRate.toFloat() / FFT_SIZE
    // Musically relevant range: skip sub-bass rumble and high-frequency noise.
    val minBin = (65f / binHz).toInt().coerceAtLeast(1)
    val maxBin = (2000f / binHz).toInt().coerceAtMost(FFT_SIZE / 2 - 1)
    val ln2 = ln(2.0)

    for (frame in 0 until numFrames) {
      fillWindowedFrame(samples, frame * hop, window, re, im)
      fft(re, im)
      for (b in minBin..maxBin) {
        val mag = sqrt(re[b] * re[b] + im[b] * im[b])
        if (mag <= 0f) continue
        val freq = b * binHz
        val midi = 69.0 + 12.0 * (ln(freq / 440.0) / ln2)
        val pitchClass = ((midi.roundToInt() % 12) + 12) % 12
        chroma[pitchClass] += mag
      }
    }

    val sum = chroma.sum()
    if (sum <= 0f) return null
    for (i in chroma.indices) chroma[i] /= sum

    return findBestKey(chroma)
  }

  private fun findBestKey(chroma: FloatArray): Pair<Int, Boolean> {
    var bestScore = Float.NEGATIVE_INFINITY
    var bestPitchClass = 0
    var bestIsMinor = false
    for (tonic in 0 until 12) {
      val majorScore = correlateChroma(chroma, MAJOR_PROFILE, tonic)
      if (majorScore > bestScore) {
        bestScore = majorScore
        bestPitchClass = tonic
        bestIsMinor = false
      }
      val minorScore = correlateChroma(chroma, MINOR_PROFILE, tonic)
      if (minorScore > bestScore) {
        bestScore = minorScore
        bestPitchClass = tonic
        bestIsMinor = true
      }
    }
    return bestPitchClass to bestIsMinor
  }

  private fun correlateChroma(chroma: FloatArray, profile: FloatArray, tonic: Int): Float {
    var sum = 0f
    for (degree in 0 until 12) sum += chroma[(degree + tonic) % 12] * profile[degree]
    return sum
  }

  /** Comb filter: phase (in frames) maximizing summed flux at `phase + k * period`. */
  private fun estimateBeatPhase(flux: FloatArray, periodFrames: Float): Float {
    val period = periodFrames.roundToInt().coerceAtLeast(1)
    var bestPhase = 0
    var bestSum = -1f
    for (phase in 0 until period) {
      var sum = 0f
      var i = phase
      while (i < flux.size) {
        sum += flux[i]
        i += period
      }
      if (sum > bestSum) {
        bestSum = sum
        bestPhase = phase
      }
    }
    return bestPhase.toFloat()
  }

  /** In-place iterative radix-2 FFT. Arrays must be a power-of-two length. */
  private fun fft(re: FloatArray, im: FloatArray) {
    bitReversePermute(re, im)
    var len = 2
    while (len <= re.size) {
      butterflyStage(re, im, len)
      len = len shl 1
    }
  }

  private fun bitReversePermute(re: FloatArray, im: FloatArray) {
    val n = re.size
    var j = 0
    for (i in 1 until n) {
      var bit = n shr 1
      while (j and bit != 0) {
        j = j xor bit
        bit = bit shr 1
      }
      j = j or bit
      if (i < j) {
        val tr = re[i]
        re[i] = re[j]
        re[j] = tr
        val ti = im[i]
        im[i] = im[j]
        im[j] = ti
      }
    }
  }

  private fun butterflyStage(re: FloatArray, im: FloatArray, len: Int) {
    val n = re.size
    val half = len / 2
    val ang = -2.0 * PI / len
    val wRe = cos(ang).toFloat()
    val wIm = sin(ang).toFloat()
    var i = 0
    while (i < n) {
      var curRe = 1f
      var curIm = 0f
      for (k in 0 until half) {
        val uRe = re[i + k]
        val uIm = im[i + k]
        val rIdx = i + k + half
        val vRe = re[rIdx] * curRe - im[rIdx] * curIm
        val vIm = re[rIdx] * curIm + im[rIdx] * curRe
        re[i + k] = uRe + vRe
        im[i + k] = uIm + vIm
        re[rIdx] = uRe - vRe
        im[rIdx] = uIm - vIm
        val nextRe = curRe * wRe - curIm * wIm
        curIm = curRe * wIm + curIm * wRe
        curRe = nextRe
      }
      i += len
    }
  }
}
