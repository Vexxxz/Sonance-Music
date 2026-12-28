package vex.sonance.app.recognition

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import java.io.ByteArrayOutputStream
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import timber.log.Timber
import vex.sonance.shazamkit.Shazam
import vex.sonance.shazamkit.models.RecognitionResult
import vex.sonance.shazamkit.models.RecognitionStatus

/** Captures microphone audio, generates Shazam acoustic fingerprints, and queries Shazam. */
object MusicRecognitionService {
  private const val PREFERRED_SAMPLE_RATE = 16000
  private const val FALLBACK_SAMPLE_RATE = 44100
  private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
  private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
  private const val RECORDING_DURATION_MS = 10000L

  private val _recognitionStatus = MutableStateFlow<RecognitionStatus>(RecognitionStatus.Ready)
  val recognitionStatus: StateFlow<RecognitionStatus> = _recognitionStatus.asStateFlow()

  private data class RecordedAudio(val data: ByteArray, val sampleRate: Int)

  private data class RecorderSession(
    val record: AudioRecord,
    val sampleRate: Int,
    val bufferSize: Int,
  )

  fun hasRecordPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
      PackageManager.PERMISSION_GRANTED

  @SuppressLint("MissingPermission")
  suspend fun recognize(context: Context): RecognitionStatus =
    withContext(Dispatchers.IO) {
      if (!hasRecordPermission(context)) {
        return@withContext RecognitionStatus.Error("Microphone permission not granted")
      }

      _recognitionStatus.value = RecognitionStatus.Listening

      try {
        val recorded = recordAudio()
        _recognitionStatus.value = RecognitionStatus.Processing

        val finalAudioData =
          preparePcm16kAudio(recorded).getOrElse { error ->
            val failure = RecognitionStatus.Error("Failed to resample audio: ${error.message}")
            _recognitionStatus.value = failure
            return@withContext failure
          }

        val signature =
          try {
            VibraSignature.fromI16(finalAudioData)
          } catch (e: Exception) {
            val failure = RecognitionStatus.Error("Failed to generate fingerprint: ${e.message}")
            _recognitionStatus.value = failure
            return@withContext failure
          }

        val sampleDurationMs =
          (finalAudioData.size / 2) * 1000L / VibraSignature.REQUIRED_SAMPLE_RATE
        val status = mapRecognitionResult(Shazam.recognize(signature, sampleDurationMs))
        _recognitionStatus.value = status
        status
      } catch (e: Exception) {
        Timber.e(e, "Recognition failed")
        val failure = RecognitionStatus.Error(e.message ?: "Recognition failed")
        _recognitionStatus.value = failure
        failure
      }
    }

  fun reset() {
    _recognitionStatus.value = RecognitionStatus.Ready
  }

  private suspend fun preparePcm16kAudio(recorded: RecordedAudio): Result<ByteArray> {
    val pcm16k =
      if (recorded.sampleRate == VibraSignature.REQUIRED_SAMPLE_RATE) {
        recorded.data
      } else {
        val decodedAudio =
          DecodedAudio(
            data = recorded.data,
            channelCount = 1,
            sampleRate = recorded.sampleRate,
            pcmEncoding = AUDIO_FORMAT,
          )
        val resampled =
          AudioResampler.resample(decodedAudio, VibraSignature.REQUIRED_SAMPLE_RATE).getOrElse {
            return Result.failure(it)
          }
        resampled.data
      }

    require(
      ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN &&
        pcm16k.isNotEmpty() &&
        pcm16k.size % 2 == 0
    ) {
      "Invalid audio format for fingerprint generation"
    }

    // Pad to at least 12 seconds (matching SongRec & official client window) if needed
    val targetBytes = 12 * VibraSignature.REQUIRED_SAMPLE_RATE * 2
    return Result.success(if (pcm16k.size < targetBytes) pcm16k.copyOf(targetBytes) else pcm16k)
  }

  private fun mapRecognitionResult(result: Result<RecognitionResult>): RecognitionStatus =
    result.fold(
      onSuccess = { RecognitionStatus.Success(it) },
      onFailure = { error ->
        val message = error.message ?: "Unknown error"
        if (message.contains("No match", ignoreCase = true)) {
          RecognitionStatus.NoMatch("No matches found. Try again with clearer audio.")
        } else {
          RecognitionStatus.Error(message)
        }
      },
    )

  @SuppressLint("MissingPermission")
  private suspend fun recordAudio(): RecordedAudio =
    withContext(Dispatchers.IO) {
      val session = createRecorderSession()
      val data = captureAudioBytes(session.record, session.bufferSize)
      if (data.isEmpty()) {
        throw IllegalStateException("No audio captured from microphone")
      }
      RecordedAudio(data, session.sampleRate)
    }

  @SuppressLint("MissingPermission")
  private fun createRecorderSession(): RecorderSession {
    var sampleRate = PREFERRED_SAMPLE_RATE
    var minBuffer = AudioRecord.getMinBufferSize(sampleRate, CHANNEL_CONFIG, AUDIO_FORMAT)
    if (minBuffer <= 0) {
      sampleRate = FALLBACK_SAMPLE_RATE
      minBuffer = AudioRecord.getMinBufferSize(sampleRate, CHANNEL_CONFIG, AUDIO_FORMAT)
    }
    var actualBufferSize = maxOf(minBuffer * 2, 4096)

    val record =
      try {
        AudioRecord(
          MediaRecorder.AudioSource.MIC,
          sampleRate,
          CHANNEL_CONFIG,
          AUDIO_FORMAT,
          actualBufferSize,
        )
      } catch (e: Exception) {
        if (sampleRate == FALLBACK_SAMPLE_RATE) throw e
        sampleRate = FALLBACK_SAMPLE_RATE
        minBuffer = AudioRecord.getMinBufferSize(sampleRate, CHANNEL_CONFIG, AUDIO_FORMAT)
        actualBufferSize = maxOf(minBuffer * 2, 4096)
        AudioRecord(
          MediaRecorder.AudioSource.MIC,
          sampleRate,
          CHANNEL_CONFIG,
          AUDIO_FORMAT,
          actualBufferSize,
        )
      }

    if (record.state != AudioRecord.STATE_INITIALIZED) {
      record.release()
      throw IllegalStateException("AudioRecord not initialized")
    }
    return RecorderSession(record, sampleRate, actualBufferSize)
  }

  private suspend fun captureAudioBytes(record: AudioRecord, bufferSize: Int): ByteArray {
    val outputStream = ByteArrayOutputStream()
    val buffer = ByteArray(bufferSize)
    val startTime = System.currentTimeMillis()

    try {
      record.startRecording()
      while (
        System.currentTimeMillis() - startTime < RECORDING_DURATION_MS && coroutineContext.isActive
      ) {
        val bytesRead = record.read(buffer, 0, buffer.size)
        if (bytesRead > 0) {
          outputStream.write(buffer, 0, bytesRead)
        } else if (bytesRead < 0) {
          Timber.w("AudioRecord read error: %d", bytesRead)
          break
        }
      }
    } finally {
      try {
        if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
          record.stop()
        }
      } catch (_: Exception) {}
      record.release()
    }
    return outputStream.toByteArray()
  }
}
