package vex.sonance.app.playback

import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Player.REPEAT_MODE_OFF
import androidx.media3.common.Player.STATE_IDLE
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vex.sonance.app.constants.PauseListenHistoryKey
import vex.sonance.app.constants.ShufflePlaylistFirstKey
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.extensions.SilentHandler
import vex.sonance.app.extensions.currentMetadata
import vex.sonance.app.extensions.metadata
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.playback.queues.EmptyQueue
import vex.sonance.app.playback.queues.Queue
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.utils.PodcastProgress
import vex.sonance.app.utils.YTPlayerUtils
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.Artist
import vex.sonance.innertube.pages.PodcastPage

/**
 * Coordinates podcast episode detection, dedicated playback speed switching, YouTube watchtime
 * progress reporting, position save/resume, and sequential show episode queueing.
 */
@androidx.annotation.OptIn(UnstableApi::class)
internal class MusicServicePodcastHelper(
  private val service: MusicService,
  private val scope: CoroutineScope,
  private val database: MusicDatabase,
  private val playerProvider: () -> ExoPlayer,
  private val updateNotificationCallback: () -> Unit,
  private val isMediaSessionReady: () -> Boolean,
  private val remainingInPlayOrder: (Int) -> Int,
  private val currentQueueProvider: () -> Queue,
  private val restoredQueueProvider: () -> Queue?,
  private val isPauseAtEndActive: () -> Boolean,
  private val currentQueueGeneration: () -> Long,
  private val isExtendingQueue: () -> Boolean,
  private val setExtendingQueue: (Boolean) -> Unit,
  private val applyShuffleOrderCallback: (Int, Int, Boolean) -> Unit,
) {
  private class EpisodeReport(
    val id: String,
    val cpn: String,
    val watchtimeUrl: String,
    var lastPositionMs: Long,
  ) {
    val startedAtMs = SystemClock.elapsedRealtime()
  }

  /** Music speed to restore once an episode ends. */
  private var speedBeforeEpisode: PlaybackParameters? = null
  private var episodeReport: EpisodeReport? = null
  @Volatile private var episodeReportRetryAtMs = 0L
  @Volatile private var episodeReportRetryId: String? = null
  private val reportingEpisode = AtomicBoolean(false)
  @Volatile private var pendingPausedReport = false

  val isCurrentEpisode: Boolean
    get() {
      val player = playerProvider()
      val metadata = player.currentMetadata ?: return false
      return PodcastProgress.get(metadata.id) != null ||
        PodcastProgress.isEpisode(metadata, maxOf(player.duration, metadata.duration * 1000L))
    }

  fun isNextItemEpisode(): Boolean {
    val player = playerProvider()
    val index = player.nextMediaItemIndex
    if (index == C.INDEX_UNSET) return false
    val metadata = player.getMediaItemAt(index).metadata ?: return false
    return PodcastProgress.get(metadata.id) != null ||
      PodcastProgress.isEpisode(metadata, metadata.duration * 1000L)
  }

  /** Applies podcast playback speed for episodes and restores prior music speed afterwards. */
  fun applyEpisodeSpeed() {
    val player = playerProvider()
    if (isCurrentEpisode) {
      if (speedBeforeEpisode == null) speedBeforeEpisode = player.playbackParameters
      val speed = PodcastProgress.speed.value
      if (player.playbackParameters.speed != speed) {
        player.playbackParameters = PlaybackParameters(speed, 1f)
      }
    } else {
      speedBeforeEpisode?.let { player.playbackParameters = it }
      speedBeforeEpisode = null
    }
    if (isMediaSessionReady()) updateNotificationCallback()
  }

  /** Reports episode watchtime to YouTube when signed in and listening history is enabled. */
  fun reportEpisodeProgress(paused: Boolean) {
    val player = playerProvider()
    val metadata = player.currentMetadata ?: return
    if (!isCurrentEpisode || YouTube.cookie.isNullOrEmpty()) return
    if (service.dataStore.get(PauseListenHistoryKey, false)) return
    val positionMs = player.currentPosition
    val durationMs = player.duration
    if (durationMs <= 0) return

    val known = episodeReport?.takeIf { it.id == metadata.id }
    if (
      known == null &&
        episodeReportRetryId == metadata.id &&
        SystemClock.elapsedRealtime() < episodeReportRetryAtMs
    ) {
      return
    }
    if (
      !paused && known != null && positionMs - known.lastPositionMs < EPISODE_REPORT_INTERVAL_MS
    ) {
      return
    }
    if (!reportingEpisode.compareAndSet(false, true)) {
      if (paused) pendingPausedReport = true
      return
    }

    scope.launch(Dispatchers.IO + SilentHandler) {
      try {
        val report =
          known
            ?: run {
              val response = YTPlayerUtils.playerResponseForMetadata(metadata.id, null)
              val tracking = response.getOrNull()?.playbackTracking
              val playbackUrl =
                tracking?.videostatsPlaybackUrl?.baseUrl
                  ?: database.format(metadata.id).first()?.playbackUrl
              val watchtimeUrl =
                tracking?.videostatsWatchtimeUrl?.baseUrl
                  ?: playbackUrl?.replace("/api/stats/playback", "/api/stats/watchtime")
              if (watchtimeUrl == null) {
                episodeReportRetryId = metadata.id
                episodeReportRetryAtMs = SystemClock.elapsedRealtime() + EPISODE_REPORT_RETRY_MS
                return@launch
              }
              val cpn = YouTube.newPlaybackNonce()
              playbackUrl?.let { YouTube.registerPlayback(null, it, cpn) }
              EpisodeReport(
                  id = metadata.id,
                  cpn = cpn,
                  watchtimeUrl = watchtimeUrl,
                  lastPositionMs = (positionMs - EPISODE_REPORT_INTERVAL_MS).coerceAtLeast(0),
                )
                .also { episodeReport = it }
            }
        YouTube.reportWatchtime(
            report.watchtimeUrl,
            report.cpn,
            report.lastPositionMs.coerceAtMost(positionMs) / 1000.0,
            positionMs / 1000.0,
            durationMs / 1000.0,
            (SystemClock.elapsedRealtime() - report.startedAtMs) / 1000.0,
            paused,
          )
          .onSuccess { status -> if (status in 200..299) report.lastPositionMs = positionMs }
      } finally {
        reportingEpisode.set(false)
        if (pendingPausedReport) {
          pendingPausedReport = false
          scope.launch { reportEpisodeProgress(paused = true) }
        }
      }
    }
  }

  fun queueNextEpisodeIfLast() {
    if (!isCurrentEpisode) return
    dropSongsAfterEpisode()
    val player = playerProvider()
    if (
      player.repeatMode == REPEAT_MODE_OFF &&
        !currentQueueProvider().hasNextPage() &&
        remainingInPlayOrder(1) == 0
    ) {
      queueNextEpisode()
    }
  }

  fun savePodcastPosition() {
    val player = playerProvider()
    val metadata = player.currentMetadata ?: return
    if (
      PodcastProgress.get(metadata.id) == null &&
        !PodcastProgress.isEpisode(metadata, player.duration)
    ) {
      return
    }
    PodcastProgress.update(metadata, player.currentPosition, player.duration)
  }

  fun resumePodcastPosition(mediaItem: MediaItem?, previous: MediaItem?, reason: Int) {
    if (previous != null && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
      PodcastProgress.markFinished(previous.mediaId)
    }
    val progress = mediaItem?.mediaId?.let(PodcastProgress::get) ?: return
    PodcastProgress.restore(progress.id)
    val player = playerProvider()
    if (progress.isInProgress && player.currentPosition < RESUME_START_WINDOW_MS) {
      player.seekTo(progress.positionMs)
    }
  }

  private fun dropSongsAfterEpisode() {
    val queue = currentQueueProvider()
    if (queue !is YouTubeQueue && queue !== EmptyQueue && queue !== restoredQueueProvider()) {
      return
    }
    val player = playerProvider()
    val current = player.currentMediaItemIndex
    if (current == C.INDEX_UNSET) return
    for (index in player.mediaItemCount - 1 downTo current + 1) {
      val metadata = player.getMediaItemAt(index).metadata ?: continue
      if (
        PodcastProgress.get(metadata.id) == null &&
          !PodcastProgress.isEpisode(metadata, metadata.duration * 1000L)
      ) {
        player.removeMediaItem(index)
      }
    }
  }

  private fun queueNextEpisode() {
    val player = playerProvider()
    val metadata = player.currentMetadata ?: return
    val showId =
      metadata.artists.firstNotNullOfOrNull { artist ->
        artist.id?.takeIf(PodcastPage::isShowBrowseId)?.let(PodcastPage::showId)
      } ?: return
    if (isExtendingQueue() || isPauseAtEndActive()) return
    setExtendingQueue(true)
    val startGeneration = currentQueueGeneration()

    scope.launch(SilentHandler) {
      try {
        val next =
          withContext(Dispatchers.IO) {
            val page = YouTube.podcast(showId).getOrNull() ?: return@withContext null
            var episodes = page.songs
            var continuation = page.songsContinuation
            var pages = 1
            while (
              episodes.none { it.id == metadata.id } &&
                continuation != null &&
                pages < NEXT_EPISODE_MAX_PAGES
            ) {
              val more = YouTube.playlistContinuation(continuation).getOrNull() ?: break
              episodes = episodes + more.songs
              continuation = more.continuation
              pages++
            }
            val index = episodes.indexOfFirst { it.id == metadata.id }
            if (index > 0) {
              episodes[index - 1].let { episode ->
                if (episode.artists.isNotEmpty()) episode
                else
                  episode.copy(
                    artists =
                      listOf(
                        Artist(
                          name = page.playlist.title,
                          id = PodcastPage.showBrowseId(showId),
                        )
                      )
                  )
              }
            } else {
              null
            }
          } ?: return@launch

        if (currentQueueGeneration() != startGeneration || player.playbackState == STATE_IDLE) {
          return@launch
        }
        if (player.currentMetadata?.id != metadata.id) return@launch

        val queued = (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId }
        if (next.id !in queued) {
          player.addMediaItem(player.currentMediaItemIndex + 1, next.toMediaItem())
        }
        if (player.shuffleModeEnabled) {
          applyShuffleOrderCallback(
            player.currentMediaItemIndex,
            player.mediaItemCount,
            service.dataStore.get(ShufflePlaylistFirstKey, false),
          )
        }
      } finally {
        setExtendingQueue(false)
      }
    }
  }

  private companion object {
    const val RESUME_START_WINDOW_MS = 5_000L
    const val EPISODE_REPORT_INTERVAL_MS = 30_000L
    const val EPISODE_REPORT_RETRY_MS = 60_000L
    const val NEXT_EPISODE_MAX_PAGES = 20
  }
}
