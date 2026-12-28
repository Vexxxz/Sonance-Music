package vex.sonance.app.playback

import android.content.Intent
import android.database.SQLException
import android.media.audiofx.AudioEffect
import android.media.audiofx.LoudnessEnhancer
import androidx.media3.common.C
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.analytics.PlaybackStats
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import vex.sonance.app.constants.AudioLoudnessPreset
import vex.sonance.app.constants.AudioLoudnessPresetKey
import vex.sonance.app.constants.AudioNormalizationKey
import vex.sonance.app.constants.DataSaverEnabledKey
import vex.sonance.app.constants.DiscordTokenKey
import vex.sonance.app.constants.EnableDiscordRPCKey
import vex.sonance.app.constants.EnableLastFMScrobblingKey
import vex.sonance.app.constants.HistoryDuration
import vex.sonance.app.constants.LastFMSessionKey
import vex.sonance.app.constants.LastFMUseNowPlaying
import vex.sonance.app.constants.LastFMUseSendLikes
import vex.sonance.app.constants.ListenBrainzEnabledKey
import vex.sonance.app.constants.ListenBrainzTokenKey
import vex.sonance.app.constants.PauseListenHistoryKey
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.AlbumEntity
import vex.sonance.app.db.entities.ArtistEntity
import vex.sonance.app.db.entities.Event
import vex.sonance.app.db.entities.FormatEntity
import vex.sonance.app.db.entities.Song
import vex.sonance.app.models.toSongEntity
import vex.sonance.app.extensions.collectLatest
import vex.sonance.app.extensions.currentMetadata
import vex.sonance.app.extensions.mediaItems
import vex.sonance.app.extensions.metadata
import vex.sonance.app.extensions.toEnum
import vex.sonance.app.generate.SongPlayStatsRepository
import vex.sonance.app.ui.screens.settings.DiscordPresenceManager
import vex.sonance.app.ui.screens.settings.ListenBrainzManager
import vex.sonance.app.utils.ScrobbleManager
import vex.sonance.app.utils.YTPlayerUtils
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.app.utils.lastfm.LastFM
import vex.sonance.app.utils.reportException
import vex.sonance.innertube.YouTube

/**
 * Manages Last.fm scrobbling, ListenBrainz submissions, Discord Rich Presence, playback stats
 * persistence, and system AudioEffect / LoudnessEnhancer sessions.
 */
@androidx.annotation.OptIn(UnstableApi::class)
internal class MusicServiceScrobbleHelper(
  private val service: MusicService,
  private val scope: CoroutineScope,
  private val database: MusicDatabase,
  private val songPlayStatsRepository: SongPlayStatsRepository,
  private val currentFormatFlow: Flow<FormatEntity?>,
  private val playerProvider: () -> ExoPlayer,
  private val currentPlayingMediaIdProvider: () -> String?,
) {
  private val scrobbleManager = ScrobbleManager(scope)

  private var listenBrainzEnabled = false
  private var listenBrainzToken = ""
  private var listenBrainzCurrentStartTs: Long = 0L
  private var listenBrainzCurrentMediaId: String? = null

  private var lastPresenceToken: String? = null
  private val presenceMutex = Mutex()
  private var lastPlaybackSpeed = 1.0f
  private var discordUpdateJob: Job? = null

  private var isAudioEffectSessionOpened = false
  private var loudnessEnhancer: LoudnessEnhancer? = null
  private var fadingLoudnessEnhancer: LoudnessEnhancer? = null

  fun startObservers() {
    observePref(EnableLastFMScrobblingKey, false) { scrobbleManager.enableScrobbling = it }
    observePref(LastFMUseNowPlaying, false) { scrobbleManager.useNowPlaying = it }
    observePref(LastFMUseSendLikes, false) { scrobbleManager.useSendLikes = it }

    scope.launch {
      service.dataStore.data
        .map { runCatching { it[LastFMSessionKey] }.getOrNull() }
        .distinctUntilChanged()
        .collect { LastFM.sessionKey = it }
    }

    scope.launch {
      service.dataStore.data
        .map { prefs ->
          val listenBrainz = prefs[ListenBrainzEnabledKey] ?: false
          val dataSaver = prefs[DataSaverEnabledKey] ?: false
          if (dataSaver) false else listenBrainz
        }
        .distinctUntilChanged()
        .collect { listenBrainzEnabled = it }
    }

    scope.launch {
      service.dataStore.data
        .map { it[ListenBrainzTokenKey] ?: "" }
        .distinctUntilChanged()
        .collect { listenBrainzToken = it }
    }

    combine(
        currentFormatFlow,
        service.dataStore.data
          .map { runCatching { it[AudioNormalizationKey] }.getOrNull() ?: true }
          .distinctUntilChanged(),
        service.dataStore.data
          .map { runCatching { it[AudioLoudnessPresetKey] }.getOrNull() }
          .distinctUntilChanged(),
      ) { format, normalizeAudio, loudnessPreset ->
        Triple(format, normalizeAudio, loudnessPreset)
      }
      .collectLatest(scope) { setupLoudnessEnhancer() }

    scope.launch {
      service.dataStore.data
        .map { prefs ->
          Triple(
            prefs[DataSaverEnabledKey] ?: false,
            prefs[EnableDiscordRPCKey] ?: true,
            prefs[DiscordTokenKey] ?: "",
          )
        }
        .distinctUntilChanged()
        .collect { ensurePresenceManager() }
    }
  }

  private fun <T> observePref(
    key: androidx.datastore.preferences.core.Preferences.Key<T>,
    defaultValue: T,
    onUpdate: (T) -> Unit,
  ) {
    scope.launch {
      service.dataStore.data
        .map { runCatching { it[key] }.getOrNull() ?: defaultValue }
        .distinctUntilChanged()
        .collect { onUpdate(it) }
    }
  }

  fun onSongStoppedOrEnded() {
    scrobbleManager.onSongStop()
    checkAndSubmitListenBrainzFinished()
  }

  fun onMediaItemTransitionReset() {
    lastPlaybackSpeed = -1.0f
    setupLoudnessEnhancer()
    discordUpdateJob?.cancel()
    onSongStoppedOrEnded()

    val player = playerProvider()
    if (player.playWhenReady && player.playbackState == androidx.media3.common.Player.STATE_READY) {
      val canonicalDur = (player.currentMetadata?.duration ?: 0) * 1000L
      val safeDur = if (canonicalDur > 0L) canonicalDur else player.duration
      scrobbleManager.onSongStart(player.currentMetadata, duration = safeDur)
      player.currentMediaItem?.mediaId?.let { mediaId ->
        if (listenBrainzCurrentMediaId != mediaId) {
          listenBrainzCurrentMediaId = mediaId
          listenBrainzCurrentStartTs = System.currentTimeMillis()
        }
        checkAndSubmitListenBrainzPlayingNow(mediaId)
      }
    }
  }

  fun syncPresenceWithMetadata() {
    if (!service.isPlayerReady.value) return
    val player = playerProvider()
    if (player.currentMetadata != null) {
      ensurePresenceManager()
    } else {
      DiscordPresenceManager.clearActivity()
    }
  }

  fun handlePlayerStateScrobble() {
    val player = playerProvider()
    val canonicalDur = (player.currentMetadata?.duration ?: 0) * 1000L
    val safeDur = if (canonicalDur > 0L) canonicalDur else player.duration
    scrobbleManager.onPlayerStateChanged(
      player.isPlaying,
      player.currentMetadata,
      duration = safeDur,
    )

    if (player.isPlaying) {
      player.currentMediaItem?.mediaId?.let { mediaId ->
        if (listenBrainzCurrentMediaId != mediaId) {
          checkAndSubmitListenBrainzFinished()
          listenBrainzCurrentMediaId = mediaId
          listenBrainzCurrentStartTs = System.currentTimeMillis()
          scrobbleManager.onSongStart(player.currentMetadata, duration = safeDur)
        }
        checkAndSubmitListenBrainzPlayingNow(mediaId)
      }
    }
  }

  fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
    if (playbackParameters.speed == lastPlaybackSpeed) return
    lastPlaybackSpeed = playbackParameters.speed
    discordUpdateJob?.cancel()
    discordUpdateJob = scope.launch {
      delay(1000)
      val player = playerProvider()
      if (
        player.playWhenReady && player.playbackState == androidx.media3.common.Player.STATE_READY
      ) {
        if (player.currentMetadata != null) {
          ensurePresenceManager()
        }
      }
    }
  }

  fun onScreenStateChanged(screenOn: Boolean) {
    val player = playerProvider()
    if (screenOn) {
      if (player.isPlaying && player.currentMetadata != null) {
        scope.launch { ensurePresenceManager() }
      }
    } else if (!player.isPlaying) {
      scope.launch(Dispatchers.IO) { DiscordPresenceManager.stop() }
    }
  }

  fun ensurePresenceManager() {
    if (!service.isPlayerReady.value) return
    scope.launch(Dispatchers.IO) {
      presenceMutex.withLock {
        val prefs = service.dataStore.data.first()
        val dataSaver = prefs[DataSaverEnabledKey] ?: false
        val enabled = prefs[EnableDiscordRPCKey] ?: true
        val key = (prefs[DiscordTokenKey] ?: "").trim()

        if (dataSaver || !enabled || key.isBlank()) {
          stopPresenceIfRunning()
          lastPresenceToken = null
          return@withLock
        }

        if (DiscordPresenceManager.isRunning() && lastPresenceToken == key) {
          DiscordPresenceManager.restart()
          return@withLock
        }

        try {
          if (DiscordPresenceManager.isRunning()) {
            DiscordPresenceManager.stop()
          }
          DiscordPresenceManager.start(
            context = service,
            token = key,
            songProvider = { currentPresenceSong() },
            positionProvider = {
              if (service.isPlayerReady.value) playerProvider().currentPosition else 0L
            },
            isPausedProvider = {
              if (!service.isPlayerReady.value) {
                true
              } else {
                val player = playerProvider()
                !(player.isPlaying ||
                  (player.playWhenReady &&
                    player.playbackState == androidx.media3.common.Player.STATE_BUFFERING))
              }
            },
          )
          lastPresenceToken = key
        } catch (ex: Exception) {
          Timber.tag(TAG).e(ex, "Failed to start presence manager")
        }
      }
    }
  }

  private fun stopPresenceIfRunning() {
    if (DiscordPresenceManager.isRunning() || DiscordPresenceManager.lastRpcStartTime != null) {
      runCatching { DiscordPresenceManager.stop() }
      lastPresenceToken = null
    }
  }

  private fun currentPresenceSong(): Song? {
    if (!service.isPlayerReady.value) return null
    val player = playerProvider()
    val mediaId = currentPlayingMediaIdProvider() ?: player.currentMetadata?.id ?: return null
    val dbSong = runBlocking(Dispatchers.IO) { database.song(mediaId).firstOrNull() }
    if (dbSong != null) return dbSong

    val meta = player.currentMetadata?.takeIf { it.id == mediaId } ?: player.currentMetadata ?: return null
    return Song(
      song = meta.toSongEntity(),
      artists = meta.artists.map { ArtistEntity(id = it.id.orEmpty(), name = it.name) },
      album =
        meta.album?.let {
          AlbumEntity(
            id = it.id,
            title = it.title,
            thumbnailUrl = meta.thumbnailUrl,
            songCount = 0,
            duration = 0,
          )
        },
    )
  }

  fun setupLoudnessEnhancer() {
    val player = playerProvider()
    val audioSessionId = player.audioSessionId
    if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId <= 0) {
      Timber.tag(TAG).w("setupLoudnessEnhancer: invalid audioSessionId ($audioSessionId)")
      return
    }

    scope.launch {
      try {
        val currentMediaId = withContext(Dispatchers.Main) { player.currentMediaItem?.mediaId }
        val normalizeAudio =
          withContext(Dispatchers.IO) {
            service.dataStore.data
              .map { runCatching { it[AudioNormalizationKey] }.getOrNull() ?: true }
              .first()
          }
        val loudnessPreset =
          withContext(Dispatchers.IO) {
            service.dataStore.data
              .map {
                runCatching { it[AudioLoudnessPresetKey] }
                  .getOrNull()
                  .toEnum(AudioLoudnessPreset.NORMAL)
              }
              .first()
          }
        val presetOffsetMb = loudnessPreset.gainOffsetMb

        if (currentMediaId == null) {
          withContext(Dispatchers.Main) { releaseLoudnessEnhancer() }
          return@launch
        }

        val format =
          if (normalizeAudio) {
            withContext(Dispatchers.IO) { database.format(currentMediaId).first() }
          } else null
        val loudness = format?.loudnessDb ?: format?.perceptualLoudnessDb

        withContext(Dispatchers.Main) {
          val normalizationGain = loudness?.let { (-it.toFloat() * 100).toInt() } ?: 0
          val clampedGain = (normalizationGain + presetOffsetMb).coerceIn(MIN_GAIN_MB, MAX_GAIN_MB)

          if (clampedGain == 0) {
            releaseLoudnessEnhancer()
            return@withContext
          }

          if (loudnessEnhancer == null) {
            try {
              loudnessEnhancer = LoudnessEnhancer(audioSessionId)
            } catch (e: Exception) {
              reportException(e)
              loudnessEnhancer = null
            }
          }
          try {
            loudnessEnhancer?.setTargetGain(clampedGain)
            loudnessEnhancer?.enabled = true
          } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Failed to apply loudness enhancement")
            reportException(e)
            releaseLoudnessEnhancer()
          }
        }
      } catch (e: Exception) {
        reportException(e)
        releaseLoudnessEnhancer()
      }
    }
  }

  fun releaseLoudnessEnhancer() {
    try {
      loudnessEnhancer?.release()
    } catch (e: Exception) {
      reportException(e)
      Timber.tag(TAG).e(e, "Error releasing LoudnessEnhancer: ${e.message}")
    } finally {
      loudnessEnhancer = null
    }
  }

  fun releaseFadingLoudnessEnhancer() {
    try {
      fadingLoudnessEnhancer?.release()
    } catch (e: Exception) {
      Timber.tag(TAG).d(e, "Failed releasing fading enhancer")
    } finally {
      fadingLoudnessEnhancer = null
    }
  }

  fun openAudioEffectSession() {
    if (isAudioEffectSessionOpened) return
    isAudioEffectSessionOpened = true
    setupLoudnessEnhancer()
    sendAudioEffectBroadcast(
      AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION,
      playerProvider().audioSessionId,
    )
  }

  fun closeAudioEffectSession() {
    if (!isAudioEffectSessionOpened) return
    isAudioEffectSessionOpened = false
    releaseLoudnessEnhancer()
    sendAudioEffectBroadcast(
      AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION,
      playerProvider().audioSessionId,
    )
  }

  fun transferAudioEffectToIncomingPlayer(oldSessionId: Int?) {
    releaseFadingLoudnessEnhancer()
    fadingLoudnessEnhancer = loudnessEnhancer
    loudnessEnhancer = null

    if (isAudioEffectSessionOpened) {
      if (oldSessionId != null && oldSessionId != C.AUDIO_SESSION_ID_UNSET && oldSessionId > 0) {
        sendAudioEffectBroadcast(
          AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION,
          oldSessionId,
        )
      }
      isAudioEffectSessionOpened = false
      openAudioEffectSession()
    } else {
      setupLoudnessEnhancer()
    }
  }

  fun onAudioSessionIdChanged(audioSessionId: Int) {
    if (!isAudioEffectSessionOpened) return
    releaseLoudnessEnhancer()
    setupLoudnessEnhancer()
    sendAudioEffectBroadcast(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION, audioSessionId)
  }

  private fun sendAudioEffectBroadcast(action: String, audioSessionId: Int) {
    service.sendBroadcast(
      Intent(action).apply {
        putExtra(AudioEffect.EXTRA_AUDIO_SESSION, audioSessionId)
        putExtra(AudioEffect.EXTRA_PACKAGE_NAME, service.packageName)
        if (action == AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION) {
          putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
        }
      }
    )
  }

  fun onPlaybackStatsReady(
    eventTime: AnalyticsListener.EventTime,
    playbackStats: PlaybackStats,
  ) {
    val window = eventTime.timeline.getWindow(eventTime.windowIndex, Timeline.Window())
    val mediaItem = window.mediaItem
    val historyDurationMs = service.dataStore[HistoryDuration]?.times(1000f) ?: 30000f

    if (
      playbackStats.totalPlayTimeMs >= historyDurationMs &&
        !service.dataStore.get(PauseListenHistoryKey, false)
    ) {
      database.query {
        incrementTotalPlayTime(mediaItem.mediaId, playbackStats.totalPlayTimeMs)
        try {
          insert(
            Event(
              songId = mediaItem.mediaId,
              timestamp = LocalDateTime.now(),
              playTime = playbackStats.totalPlayTimeMs,
            )
          )
        } catch (_: SQLException) {}
      }

      val meta = mediaItem.metadata
      val title = meta?.title ?: mediaItem.mediaMetadata.title?.toString().orEmpty()
      val artist =
        meta?.artists?.joinToString(", ") { it.name }
          ?: mediaItem.mediaMetadata.artist?.toString().orEmpty()
      val durationMs =
        if (window.durationMs > 0 && window.durationMs != C.TIME_UNSET) {
          window.durationMs
        } else {
          meta?.duration?.takeIf { it > 0 }?.toLong()?.times(1000L) ?: 0L
        }
      val completed =
        if (durationMs > 0L) {
          (playbackStats.totalPlayTimeMs.toFloat() / durationMs.toFloat()) >= 0.85f
        } else {
          playbackStats.totalPlayTimeMs >= historyDurationMs
        }
      scope.launch(Dispatchers.IO) {
        songPlayStatsRepository.recordListenedMs(
          title = title,
          artist = artist,
          videoId = mediaItem.mediaId,
          artworkUrl = meta?.thumbnailUrl ?: mediaItem.mediaMetadata.artworkUri?.toString(),
          listenedMs = playbackStats.totalPlayTimeMs,
          completed = completed,
        )
      }
    }

    if (playbackStats.totalPlayTimeMs >= historyDurationMs) {
      scope.launch(Dispatchers.IO) {
        val playbackUrl =
          database.format(mediaItem.mediaId).first()?.playbackUrl
            ?: YTPlayerUtils.playerResponseForMetadata(mediaItem.mediaId, null)
              .getOrNull()
              ?.playbackTracking
              ?.videostatsPlaybackUrl
              ?.baseUrl
        playbackUrl?.let {
          YouTube.registerPlayback(null, it).onFailure { reportException(it) }
        }
      }
    }
  }

  private fun checkAndSubmitListenBrainzFinished() {
    listenBrainzCurrentMediaId?.let { mediaId ->
      val startTs = listenBrainzCurrentStartTs
      if (startTs > 0) {
        submitListenBrainzForMediaId(
          mediaId = mediaId,
          isFinished = true,
          startMs = startTs,
          endMs = System.currentTimeMillis(),
        )
      }
    }
    listenBrainzCurrentStartTs = 0L
    listenBrainzCurrentMediaId = null
  }

  private fun checkAndSubmitListenBrainzPlayingNow(mediaId: String) {
    submitListenBrainzForMediaId(mediaId = mediaId, isFinished = false)
  }

  private fun submitListenBrainzForMediaId(
    mediaId: String,
    isFinished: Boolean,
    startMs: Long = 0L,
    endMs: Long = 0L,
  ) {
    val cleanToken = listenBrainzToken.trim()
    if (!listenBrainzEnabled || cleanToken.isBlank()) return

    scope.launch {
      val mediaMetadata = playerProvider().mediaItems.find { it.mediaId == mediaId }?.metadata
      val dbSong = if (mediaMetadata == null) database.song(mediaId).firstOrNull() else null

      val title = mediaMetadata?.title ?: dbSong?.song?.title ?: return@launch
      val artistNames =
        mediaMetadata?.artists?.joinToString(" & ") { it.name }
          ?: dbSong?.artists?.joinToString(" & ") { it.name }
          ?: ""
      val releaseName = mediaMetadata?.album?.title ?: dbSong?.album?.title ?: ""
      val durationMs =
        mediaMetadata?.duration?.takeIf { it != -1 }?.times(1000L)
          ?: dbSong?.song?.duration?.takeIf { it != -1 }?.times(1000L)
          ?: 0L

      if (isFinished) {
        ListenBrainzManager.submitFinished(
          context = service,
          token = cleanToken,
          title = title,
          artistNames = artistNames,
          releaseName = releaseName,
          durationMs = durationMs,
          startMs = startMs,
          endMs = endMs,
        )
      } else {
        ListenBrainzManager.submitPlayingNow(
          context = service,
          token = cleanToken,
          title = title,
          artistNames = artistNames,
          releaseName = releaseName,
          durationMs = durationMs,
          positionMs = 0L,
        )
      }
    }
  }

  fun release() {
    DiscordPresenceManager.stop()
    releaseLoudnessEnhancer()
    releaseFadingLoudnessEnhancer()
    discordUpdateJob?.cancel()
  }

  private companion object {
    const val TAG = "MusicService"
    const val MAX_GAIN_MB = 1000
    const val MIN_GAIN_MB = -1500
  }
}
