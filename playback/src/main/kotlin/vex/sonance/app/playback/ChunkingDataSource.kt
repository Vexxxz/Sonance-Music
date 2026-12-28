package vex.sonance.app.playback

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import androidx.media3.datasource.TransferListener
import java.io.IOException
import java.io.InterruptedIOException

/**
 * Wraps an upstream [DataSource] to fetch media in bounded byte chunks, transparently reconnecting
 * across premature EOFs and transient socket errors up to [maxRetries].
 */
class ChunkingDataSource(
  private val upstream: DataSource,
  private val chunkSize: Long,
  private val maxRetries: Int = 3,
) : DataSource {

  private sealed interface ReopenOutcome {
    data object Opened : ReopenOutcome

    data object EndOfInput : ReopenOutcome

    data object RetryableFailure : ReopenOutcome
  }

  private var dataSpec: DataSpec? = null
  private var bytesToRead: Long = C.LENGTH_UNSET.toLong()
  private var bytesReadTotal: Long = 0
  private var isOpened = false

  override fun addTransferListener(transferListener: TransferListener) {
    upstream.addTransferListener(transferListener)
  }

  override fun open(dataSpec: DataSpec): Long {
    this.dataSpec = dataSpec
    this.bytesReadTotal = 0
    this.bytesToRead = dataSpec.length
    this.isOpened = true

    openNextChunk()
    return bytesToRead
  }

  override fun read(buffer: ByteArray, offset: Int, readLength: Int): Int {
    if (readLength == 0) return 0
    if (!isOpened || isExpectedEof()) return C.RESULT_END_OF_INPUT

    var attempts = 0
    var lastException: Exception? = null

    while (attempts <= maxRetries) {
      val initialRead = readUpstreamOrRecord(buffer, offset, readLength) { lastException = it }
      if (initialRead > 0) {
        bytesReadTotal += initialRead
        return initialRead
      }
      if (isExpectedEof()) return C.RESULT_END_OF_INPUT

      closeUpstreamQuietly()

      when (
        reopenNextChunk(attempts) { ex, nextAttempts ->
          attempts = nextAttempts
          lastException = ex
        }
      ) {
        ReopenOutcome.EndOfInput -> return C.RESULT_END_OF_INPUT
        ReopenOutcome.RetryableFailure -> Unit
        ReopenOutcome.Opened -> {
          val retryRead = readUpstreamOrRecord(buffer, offset, readLength) { lastException = it }
          if (retryRead > 0) {
            bytesReadTotal += retryRead
            return retryRead
          }
          if (isExpectedEof()) return C.RESULT_END_OF_INPUT
          attempts++
        }
      }

      if (attempts <= maxRetries) {
        sleepRetryBackoff(attempts)
      }
    }

    if (bytesToRead != C.LENGTH_UNSET.toLong() && bytesReadTotal < bytesToRead) {
      throw IOException(
        "Premature EOF: expected $bytesToRead bytes, but only received $bytesReadTotal bytes after $maxRetries retries",
        lastException,
      )
    }
    lastException?.let { throw IOException("Failed to read chunk after $maxRetries retries", it) }
    return C.RESULT_END_OF_INPUT
  }

  override fun getUri(): Uri? = upstream.uri

  override fun close() {
    isOpened = false
    upstream.close()
  }

  private fun isExpectedEof(): Boolean =
    bytesToRead != C.LENGTH_UNSET.toLong() && bytesReadTotal >= bytesToRead

  private fun openNextChunk() {
    val currentDataSpec = this.dataSpec ?: throw IOException("DataSpec is null")
    val position = currentDataSpec.position + bytesReadTotal
    val length =
      if (bytesToRead == C.LENGTH_UNSET.toLong()) {
        chunkSize
      } else {
        val remaining = bytesToRead - bytesReadTotal
        if (remaining <= 0L) return
        minOf(chunkSize, remaining)
      }

    val chunkDataSpec = currentDataSpec.buildUpon().setPosition(position).setLength(length).build()
    upstream.open(chunkDataSpec)
  }

  private inline fun readUpstreamOrRecord(
    buffer: ByteArray,
    offset: Int,
    readLength: Int,
    onError: (Exception) -> Unit,
  ): Int =
    try {
      upstream.read(buffer, offset, readLength)
    } catch (e: InterruptedIOException) {
      throw e
    } catch (e: Exception) {
      onError(e)
      C.RESULT_END_OF_INPUT
    }

  private inline fun reopenNextChunk(
    currentAttempts: Int,
    recordFailure: (Exception, Int) -> Unit,
  ): ReopenOutcome =
    try {
      openNextChunk()
      ReopenOutcome.Opened
    } catch (e: InvalidResponseCodeException) {
      if (e.responseCode == 416) {
        ReopenOutcome.EndOfInput
      } else {
        val nextAttempts = currentAttempts + 1
        recordFailure(e, nextAttempts)
        if (nextAttempts > maxRetries) throw e
        ReopenOutcome.RetryableFailure
      }
    } catch (e: DataSourceException) {
      @Suppress("DEPRECATION")
      if (e.reason == DataSourceException.POSITION_OUT_OF_RANGE) {
        ReopenOutcome.EndOfInput
      } else {
        val nextAttempts = currentAttempts + 1
        recordFailure(e, nextAttempts)
        if (nextAttempts > maxRetries) throw e
        ReopenOutcome.RetryableFailure
      }
    } catch (e: Exception) {
      val nextAttempts = currentAttempts + 1
      recordFailure(e, nextAttempts)
      if (nextAttempts > maxRetries) {
        throw IOException("Failed to reconnect chunk after $maxRetries retries", e)
      }
      ReopenOutcome.RetryableFailure
    }

  private fun closeUpstreamQuietly() {
    runCatching { upstream.close() }
  }

  private fun sleepRetryBackoff(attempt: Int) {
    try {
      Thread.sleep((attempt * 50L).coerceAtMost(250L))
    } catch (e: InterruptedException) {
      Thread.currentThread().interrupt()
      throw InterruptedIOException("Interrupted during chunk retry backoff").apply {
        initCause(e)
      }
    }
  }
}

class ChunkingDataSourceFactory(
  private val upstreamFactory: DataSource.Factory,
  private val chunkSize: Long = 5L * 1024 * 1024, // 5MB chunks
) : DataSource.Factory {
  override fun createDataSource(): DataSource =
    ChunkingDataSource(upstreamFactory.createDataSource(), chunkSize)
}
