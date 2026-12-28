package vex.sonance.app.playback

import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import vex.sonance.app.R
import vex.sonance.app.constants.AutoplayOnAutomotiveConnectKey
import vex.sonance.app.constants.DataSaverEnabledKey
import vex.sonance.app.constants.HideExplicitKey
import vex.sonance.app.constants.HideVideoSongsKey
import vex.sonance.app.constants.MediaSessionConstants
import vex.sonance.app.constants.PodcastHidePlayedKey
import vex.sonance.app.constants.SongSortType
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.PlaylistEntity
import vex.sonance.app.db.entities.Song
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.extensions.toggleRepeatMode
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.spotify.SpotifyCuratedShelf
import vex.sonance.app.spotify.SpotifyPlaybackResolver
import vex.sonance.app.ui.component.toSongItem
import vex.sonance.app.utils.AutomotiveArtwork.withAutomotiveArtworkUri
import vex.sonance.app.utils.EpisodeDates
import vex.sonance.app.utils.PodcastProgress
import vex.sonance.app.utils.PodcastShowStore
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.app.utils.reportException
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.Artist
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.WatchEndpoint
import vex.sonance.innertube.models.filterExplicit
import vex.sonance.innertube.models.filterVideoSongs
import vex.sonance.innertube.pages.PlaylistPage
import vex.sonance.innertube.pages.PodcastPage

/**
 * [MediaLibrarySession.Callback] powering Android Auto / Automotive OS browsing, voice search,
 * playback resumption, and session command authorization for [MusicService].
 */
@androidx.annotation.OptIn(UnstableApi::class)
class MediaLibrarySessionCallback
@Inject
constructor(
  @ApplicationContext val context: Context,
  val database: MusicDatabase,
  val downloadUtil: DownloadUtil,
  private val podcastShows: PodcastShowStore,
  private val spotifyPlaybackResolver: SpotifyPlaybackResolver,
) : MediaLibrarySession.Callback {
  private val scope = CoroutineScope(Dispatchers.Main) + Job()
  lateinit var service: MusicService
  var toggleLike: () -> Unit = {}
  var toggleStartRadio: () -> Unit = {}
  var toggleLibrary: () -> Unit = {}

  /**
   * Invoked when an automotive controller connects so the currently playing item's artwork can be
   * warmed and embedded.
   */
  var onAutomotiveConnected: () -> Unit = {}

  @Volatile private var librarySession: MediaLibrarySession? = null
  private val liveUpdatesStarted = AtomicBoolean(false)

  private val itemFactory = MediaLibraryItemFactory(context, downloadUtil)
  private val spotifyRepo =
    MediaLibrarySpotifyRepository(
      context = context,
      scope = scope,
      database = database,
      spotifyPlaybackResolver = spotifyPlaybackResolver,
      items = itemFactory,
      onHomeChanged = ::notifyHomeChanged,
      onPodcastChanged = { notifyChildrenChanged(MusicService.PODCAST) },
    )
  private val voiceSearchResolver =
    MediaLibraryVoiceSearchResolver(
      context = context,
      database = database,
      items = itemFactory,
      spotifyRepo = spotifyRepo,
      serviceProvider = { if (::service.isInitialized) service else null },
      showEpisodesLoader = ::showEpisodes,
      hidePlayedEpisodes = { withoutHiddenEpisodes() },
    )

  @Volatile private var cachedNewEpisodes: List<SongItem> = emptyList()
  @Volatile private var newEpisodesAtMs = 0L
  @Volatile private var newEpisodesShows: Set<String> = emptySet()

  private val trustedAutomotivePackages =
    setOf(
      "com.google.android.projection.gearhead",
      "com.google.android.gms.car",
      "com.android.systemui",
    )

  @OptIn(FlowPreview::class)
  private fun startLiveUpdates() {
    scope.launch {
      database
        .events()
        .map { events -> events.take(HISTORY_SIZE).map { it.song.id } }
        .distinctUntilChanged()
        .drop(1)
        .debounce(LIVE_UPDATE_DEBOUNCE_MS)
        .collect { notifyChildrenChanged(MusicService.HISTORY) }
    }
    scope.launch {
      PodcastProgress.entries
        .map { entries ->
          entries.values
            .sortedByDescending { it.updatedAt }
            .map { "${it.id}:${it.finished}:${it.dismissed}:${((it.fraction ?: 0f) * 20).toInt()}" }
        }
        .distinctUntilChanged()
        .drop(1)
        .debounce(LIVE_UPDATE_DEBOUNCE_MS)
        .collect {
          notifyChildrenChanged(MusicService.PODCAST)
          savedPodcastIds().forEach {
            notifyChildrenChanged("${MusicService.YOUTUBE_PLAYLIST}/$it")
          }
        }
    }
  }

  private fun notifyChildrenChanged(parentId: String) {
    val session = librarySession ?: return
    scope.launch(Dispatchers.Main) {
      runCatching { session.notifyChildrenChanged(parentId, Int.MAX_VALUE, null) }
    }
  }

  private fun notifyHomeChanged(shelves: List<SpotifyCuratedShelf>) {
    val session = librarySession ?: return
    scope.launch(Dispatchers.Main) {
      runCatching {
        session.notifyChildrenChanged(MusicService.HOME, Int.MAX_VALUE, null)
        session.notifyChildrenChanged(MusicService.PLAYLIST, Int.MAX_VALUE, null)
        shelves.forEach { shelf ->
          session.notifyChildrenChanged(
            "${MusicService.HOME_SECTION}/${spotifyRepo.homeSectionKey(shelf)}",
            Int.MAX_VALUE,
            null,
          )
        }
      }
    }
  }

  private fun isVerifiedAutomotiveController(controller: MediaSession.ControllerInfo): Boolean {
    val claimedPackage = controller.packageName
    if (claimedPackage !in trustedAutomotivePackages) return false
    val actualUid =
      try {
        context.packageManager.getPackageUid(claimedPackage, 0)
      } catch (_: PackageManager.NameNotFoundException) {
        return false
      }
    return actualUid == controller.uid
  }

  private fun isAuthorizedController(
    session: MediaSession,
    controller: MediaSession.ControllerInfo,
  ): Boolean =
    controller.isTrusted ||
      session.isMediaNotificationController(controller) ||
      isVerifiedAutomotiveController(controller)

  private fun isAutomotiveBrowser(browser: MediaSession.ControllerInfo): Boolean =
    browser.packageName in trustedAutomotivePackages

  override fun onConnect(
    session: MediaSession,
    controller: MediaSession.ControllerInfo,
  ): MediaSession.ConnectionResult {
    val connectionResult = super.onConnect(session, controller)
    val availableSessionCommands =
      if (isAuthorizedController(session, controller)) {
        connectionResult.availableSessionCommands
          .buildUpon()
          .apply { AUTHORIZED_CUSTOM_COMMANDS.forEach(::add) }
          .build()
      } else {
        connectionResult.availableSessionCommands
      }

    if (isVerifiedAutomotiveController(controller)) {
      onAutomotiveConnected()
    }
    if (isAutomotiveBrowser(controller)) {
      spotifyRepo.prefetchHome()
    }

    val availablePlayerCommands =
      if (session.isMediaNotificationController(controller)) {
        connectionResult.availablePlayerCommands
          .buildUpon()
          .remove(Player.COMMAND_GET_TIMELINE)
          .build()
      } else {
        connectionResult.availablePlayerCommands
      }

    return MediaSession.ConnectionResult.accept(availableSessionCommands, availablePlayerCommands)
  }

  override fun onCustomCommand(
    session: MediaSession,
    controller: MediaSession.ControllerInfo,
    customCommand: SessionCommand,
    args: Bundle,
  ): ListenableFuture<SessionResult> {
    val action = customCommand.customAction
    val isToggleCommand = action in TOGGLE_ACTIONS
    val isItemCommand = action in ITEM_ACTIONS

    if ((isToggleCommand || isItemCommand) && !isAuthorizedController(session, controller)) {
      return Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_PERMISSION_DENIED))
    }
    if (action in EPISODE_PLAYER_COMMANDS && !service.isCurrentEpisode) {
      return Futures.immediateFuture(SessionResult(SessionError.ERROR_INVALID_STATE))
    }

    if (isItemCommand) {
      val mediaId =
        args.getString(MediaConstants.EXTRA_KEY_MEDIA_ID)
          ?: return Futures.immediateFuture(SessionResult(SessionError.ERROR_BAD_VALUE))
      return scope.future {
        val handled =
          when (action) {
            MediaSessionConstants.ACTION_ITEM_LIKE -> likeItem(mediaId)
            MediaSessionConstants.ACTION_ITEM_FOLLOW -> setShowFollowed(mediaId, true)
            MediaSessionConstants.ACTION_ITEM_UNFOLLOW -> setShowFollowed(mediaId, false)
            MediaSessionConstants.ACTION_ITEM_DISMISS -> {
              PodcastProgress.dismiss(mediaId.substringAfterLast("/"))
              true
            }
            else -> playItemNext(mediaId)
          }
        SessionResult(if (handled) SessionResult.RESULT_SUCCESS else SessionError.ERROR_BAD_VALUE)
      }
    }

    dispatchPlayerToggleCommand(session, action)
    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
  }

  private fun dispatchPlayerToggleCommand(session: MediaSession, action: String) {
    when (action) {
      MediaSessionConstants.ACTION_TOGGLE_LIKE -> toggleLike()
      MediaSessionConstants.ACTION_TOGGLE_START_RADIO -> toggleStartRadio()
      MediaSessionConstants.ACTION_TOGGLE_LIBRARY -> toggleLibrary()
      MediaSessionConstants.ACTION_TOGGLE_SHUFFLE ->
        session.player.shuffleModeEnabled = !session.player.shuffleModeEnabled
      MediaSessionConstants.ACTION_TOGGLE_REPEAT_MODE -> session.player.toggleRepeatMode()
      MediaSessionConstants.ACTION_EPISODE_SKIP_BACK ->
        session.player.seekTo(
          (session.player.currentPosition - PodcastProgress.SKIP_BACK_MS).coerceAtLeast(0)
        )
      MediaSessionConstants.ACTION_EPISODE_SKIP_FORWARD -> {
        val target = session.player.currentPosition + PodcastProgress.SKIP_FORWARD_MS
        val duration = session.player.duration
        session.player.seekTo(if (duration > 0) target.coerceAtMost(duration) else target)
      }
      MediaSessionConstants.ACTION_EPISODE_SPEED -> PodcastProgress.cycleSpeed()
    }
  }

  /**
   * Handles playback resumption requests from Android Auto / Automotive OS when
   * [AutoplayOnAutomotiveConnectKey] is enabled.
   */
  @Deprecated("Deprecated in MediaLibrarySession.Callback")
  override fun onPlaybackResumption(
    mediaSession: MediaSession,
    controller: MediaSession.ControllerInfo,
  ): ListenableFuture<MediaItemsWithStartPosition> {
    if (!isAutomotiveBrowser(controller) && !isVerifiedAutomotiveController(controller)) {
      return SettableFuture.create()
    }
    return scope.future(Dispatchers.Main) {
      val autoplay = context.dataStore.get(AutoplayOnAutomotiveConnectKey, false)
      if (!autoplay) {
        awaitCancellation()
      }
      if (!::service.isInitialized) {
        return@future MediaItemsWithStartPosition(emptyList(), 0, C.TIME_UNSET)
      }
      val player = service.player
      if (player.mediaItemCount <= 0) {
        return@future MediaItemsWithStartPosition(emptyList(), 0, C.TIME_UNSET)
      }
      val index =
        player.currentMediaItemIndex
          .takeIf { it != C.INDEX_UNSET }
          ?.coerceIn(0, player.mediaItemCount - 1) ?: 0
      val items = List(player.mediaItemCount) { player.getMediaItemAt(it) }
      MediaItemsWithStartPosition(items, index, player.currentPosition)
    }
  }

  override fun onGetLibraryRoot(
    session: MediaLibrarySession,
    browser: MediaSession.ControllerInfo,
    params: MediaLibraryService.LibraryParams?,
  ): ListenableFuture<LibraryResult<MediaItem>> {
    val isAutomotive = isAutomotiveBrowser(browser)
    val rootExtras =
      Bundle().apply {
        putBoolean("android.media.browse.CONTENT_STYLE_SUPPORTED", true)
        putBoolean("android.media.browse.SEARCH_SUPPORTED", true)
        if (isAutomotive) {
          params?.extras?.let { extras ->
            if (extras.containsKey(MediaConstants.EXTRAS_KEY_MEDIA_ART_SIZE_PIXELS)) {
              putInt(
                MediaConstants.EXTRAS_KEY_MEDIA_ART_SIZE_PIXELS,
                extras.getInt(MediaConstants.EXTRAS_KEY_MEDIA_ART_SIZE_PIXELS),
              )
            }
          }
        }
      }

    val rootParams =
      MediaLibraryService.LibraryParams.Builder()
        .setOffline(params?.isOffline ?: false)
        .setRecent(params?.isRecent ?: false)
        .setSuggested(params?.isSuggested ?: false)
        .setExtras(rootExtras)
        .build()

    return with(itemFactory) {
      Futures.immediateFuture(
        LibraryResult.ofItem(rootMediaItem(), rootParams.withContentStyleHints(isAutomotive))
      )
    }
  }

  override fun onGetChildren(
    session: MediaLibrarySession,
    browser: MediaSession.ControllerInfo,
    parentId: String,
    page: Int,
    pageSize: Int,
    params: MediaLibraryService.LibraryParams?,
  ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
    librarySession = session
    if (liveUpdatesStarted.compareAndSet(false, true)) startLiveUpdates()
    val isAutomotive = isAutomotiveBrowser(browser)

    return scope.future(Dispatchers.IO) {
      with(itemFactory) {
        if (parentId == MusicService.ROOT && params?.isSuggested == true) {
          return@future LibraryResult.ofItemList(
            withAutomotiveArtworkIfNeeded(
              isAutomotive,
              spotifyRepo.suggestedHomeSongs().paginate(page, pageSize),
            ),
            params.withContentStyleHints(isAutomotive),
          )
        }
        if (parentId == MusicService.ROOT && params?.isRecent == true) {
          val recent =
            database.songsByCreateDateAsc().first().take(50).map {
              it.toLibraryMediaItem(MusicService.SONG)
            }
          return@future LibraryResult.ofItemList(
            withAutomotiveArtworkIfNeeded(isAutomotive, recent.paginate(page, pageSize)),
            params.withContentStyleHints(isAutomotive),
          )
        }

        val children = resolveChildren(parentId, isAutomotive)
        val paged = children.paginate(page, pageSize)
        LibraryResult.ofItemList(
          withAutomotiveArtworkIfNeeded(isAutomotive, paged),
          params.withContentStyleHints(isAutomotive),
        )
      }
    }
  }

  private suspend fun resolveChildren(parentId: String, isAutomotive: Boolean): List<MediaItem> =
    with(itemFactory) {
      when (parentId) {
        MusicService.ROOT -> rootChildren()
        MusicService.HOME -> spotifyRepo.homeShelves()
        MusicService.LIBRARY -> libraryChildren()
        MusicService.HISTORY -> historySongs()
        MusicService.PODCAST -> podcastTab()
        MusicService.SONG ->
          database.songsByCreateDateAsc().first().map { it.toLibraryMediaItem(parentId) }
        MusicService.ARTIST ->
          database.artistsByCreateDateAsc().first().map { artist ->
            browsableMediaItem(
              "${MusicService.ARTIST}/${artist.id}",
              artist.artist.name,
              context.resources.getQuantityString(
                R.plurals.n_song,
                artist.songCount,
                artist.songCount,
              ),
              artist.artist.thumbnailUrl?.toUri(),
              MediaMetadata.MEDIA_TYPE_ARTIST,
              singleItemStyle = artistItemStyle(isAutomotive),
            )
          }
        MusicService.ALBUM ->
          database.albumsByCreateDateAsc().first().map { album ->
            browsableMediaItem(
              "${MusicService.ALBUM}/${album.id}",
              album.album.title,
              album.artists.joinToString { it.name },
              album.album.thumbnailUrl?.toUri(),
              MediaMetadata.MEDIA_TYPE_ALBUM,
              singleItemStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
            )
          }
        MusicService.PLAYLIST -> resolvePlaylistTabChildren()
        else -> resolvePrefixedChildren(parentId)
      }
    }

  private suspend fun resolvePlaylistTabChildren(): List<MediaItem> =
    with(itemFactory) {
      val likedSongCount = database.likedSongsCount().first()
      val downloadedSongCount = downloadUtil.downloads.value.size
      val spotifyPlaylists =
        spotifyRepo.editorialShelves().flatMap { it.playlists }.distinctBy { it.id }

      listOf(likedSongsMediaItem(likedSongCount), downloadedSongsMediaItem(downloadedSongCount)) +
        database.playlistsByCreateDateAsc().first().map { it.toBrowsableMediaItem() } +
        spotifyPlaylists.map { it.toBrowsableMediaItem() }
    }

  private suspend fun resolvePrefixedChildren(parentId: String): List<MediaItem> =
    with(itemFactory) {
      when {
        parentId == MusicService.HOME_SECTION ||
          parentId.startsWith("${MusicService.HOME_SECTION}/") -> {
          val sectionId = parentId.removePrefix(MusicService.HOME_SECTION).removePrefix("/")
          spotifyRepo.homeSectionSongs(sectionId)
        }
        parentId.startsWith("${MusicService.SPOTIFY_PLAYLIST}/") -> {
          val playlistId = parentId.removePrefix("${MusicService.SPOTIFY_PLAYLIST}/")
          val songs = spotifyRepo.playlistSongs(playlistId)
          if (songs.isEmpty()) emptyList()
          else listOf(shuffleMediaItem(parentId)) + songs.map { it.toLibraryMediaItem(parentId) }
        }
        parentId.startsWith("${MusicService.SPOTIFY_SHOW}/") -> {
          val showId = parentId.removePrefix("${MusicService.SPOTIFY_SHOW}/")
          val songs = spotifyRepo.showEpisodes(showId)
          if (songs.isEmpty()) emptyList()
          else listOf(shuffleMediaItem(parentId)) + songs.map { it.toLibraryMediaItem(parentId) }
        }
        parentId.startsWith("${MusicService.ARTIST}/") ->
          database
            .artistSongsByCreateDateAsc(parentId.removePrefix("${MusicService.ARTIST}/"))
            .first()
            .map { it.toLibraryMediaItem(parentId) }
        parentId.startsWith("${MusicService.ALBUM}/") ->
          database.albumSongs(parentId.removePrefix("${MusicService.ALBUM}/")).first().map {
            it.toLibraryMediaItem(parentId)
          }
        parentId.startsWith("${MusicService.PLAYLIST}/") -> {
          val playlistId = parentId.removePrefix("${MusicService.PLAYLIST}/")
          val songs = loadLibraryPlaylistSongs(playlistId)
          listOf(shuffleMediaItem(parentId)) + songs.map { it.toLibraryMediaItem(parentId) }
        }
        parentId.startsWith("${MusicService.YOUTUBE_ARTIST}/") -> {
          val artistId = parentId.removePrefix("${MusicService.YOUTUBE_ARTIST}/")
          YouTube.artist(artistId).getOrNull()?.sections.orEmpty().flatMap { section ->
            with(voiceSearchResolver) { section.items.withHideSettings() }
              .filterNot { it is ArtistItem }
              .mapNotNull { it.toSearchMediaItem(parentId) }
              .take(MediaLibrarySpotifyRepository.HOME_SHELF_PREVIEW_SIZE)
              .map { it.withGroupTitle(section.title) }
          }
        }
        parentId.startsWith("${MusicService.YOUTUBE_PLAYLIST}/") -> {
          val playlistId = parentId.removePrefix("${MusicService.YOUTUBE_PLAYLIST}/")
          resolveYouTubePlaylistChildren(playlistId, parentId)
        }
        else -> emptyList()
      }
    }

  private suspend fun loadLibraryPlaylistSongs(playlistId: String): List<Song> =
    when (playlistId) {
      PlaylistEntity.LIKED_PLAYLIST_ID ->
        database.likedSongs(SongSortType.CREATE_DATE, descending = true).first()
      PlaylistEntity.DOWNLOADED_PLAYLIST_ID -> {
        val downloads = downloadUtil.downloads.value
        database
          .allSongs()
          .flowOn(Dispatchers.IO)
          .map { songs ->
            songs
              .filter { downloads[it.id]?.state == Download.STATE_COMPLETED }
              .sortedBy { downloads[it.id]?.updateTimeMs ?: 0L }
          }
          .first()
      }
      else -> database.playlistSongs(playlistId).map { list -> list.map { it.song } }.first()
    }

  private suspend fun resolveYouTubePlaylistChildren(
    playlistId: String,
    parentId: String,
  ): List<MediaItem> =
    with(itemFactory) {
      try {
        val page = YouTube.playlist(playlistId).getOrNull()
        val episodes = page?.takeIf { it.playlist.isPodcast }?.let { showEpisodes(it) }
        episodes?.forEach(PodcastProgress::mergeRemote)
        val songs =
          (episodes?.withoutHiddenEpisodes() ?: page?.songs)
            ?.take(100)
            ?.filterExplicit(context.dataStore.get(HideExplicitKey, false))
            ?.filterVideoSongs(
              context.dataStore.get(HideVideoSongsKey, false) ||
                context.dataStore.get(DataSaverEnabledKey, false)
            ) ?: emptyList()

        listOf(shuffleMediaItem(parentId)) + songs.map { it.toLibraryMediaItem(parentId) }
      } catch (e: Exception) {
        reportException(e)
        emptyList()
      }
    }

  override fun onGetItem(
    session: MediaLibrarySession,
    browser: MediaSession.ControllerInfo,
    mediaId: String,
  ): ListenableFuture<LibraryResult<MediaItem>> {
    val isAutomotive = isAutomotiveBrowser(browser)
    return scope.future(Dispatchers.IO) {
      getMediaItem(mediaId, isAutomotive)
        ?.let { item -> if (isAutomotive) withAutomotiveArtwork(listOf(item)).first() else item }
        ?.let { LibraryResult.ofItem(it, null) }
        ?: LibraryResult.ofError(SessionError.ERROR_UNKNOWN)
    }
  }

  override fun onSearch(
    session: MediaLibrarySession,
    browser: MediaSession.ControllerInfo,
    query: String,
    params: MediaLibraryService.LibraryParams?,
  ): ListenableFuture<LibraryResult<Void>> {
    session.notifySearchResultChanged(browser, query, 1, params)
    return Futures.immediateFuture(LibraryResult.ofVoid())
  }

  override fun onGetSearchResult(
    session: MediaLibrarySession,
    browser: MediaSession.ControllerInfo,
    query: String,
    page: Int,
    pageSize: Int,
    params: MediaLibraryService.LibraryParams?,
  ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
    val isAutomotive = isAutomotiveBrowser(browser)
    return scope.future(Dispatchers.IO) {
      with(itemFactory) {
        if (query.isEmpty()) {
          return@future LibraryResult.ofItemList(
            emptyList(),
            params.withContentStyleHints(isAutomotive),
          )
        }
        try {
          val searchResults = voiceSearchResolver.buildTextSearchResults(query)
          LibraryResult.ofItemList(
            withAutomotiveArtworkIfNeeded(isAutomotive, searchResults.paginate(page, pageSize)),
            params.withContentStyleHints(isAutomotive),
          )
        } catch (e: Exception) {
          reportException(e)
          LibraryResult.ofItemList(emptyList(), params.withContentStyleHints(isAutomotive))
        }
      }
    }
  }

  suspend fun voiceSearchQueue(
    rawQuery: String?,
    extras: Bundle?,
  ): MediaItemsWithStartPosition? = voiceSearchResolver.voiceSearchQueue(rawQuery, extras)

  override fun onSetMediaItems(
    mediaSession: MediaSession,
    controller: MediaSession.ControllerInfo,
    mediaItems: MutableList<MediaItem>,
    startIndex: Int,
    startPositionMs: Long,
  ): ListenableFuture<MediaItemsWithStartPosition> =
    scope.future(Dispatchers.IO) {
      resolveMediaItems(mediaItems, startIndex, startPositionMs).also { result ->
        if (result.mediaItems.isNotEmpty() && ::service.isInitialized) {
          withContext(Dispatchers.Main) { service.releaseQueueToSession() }
        }
        result.mediaItems.getOrNull(result.startIndex)?.let { item ->
          if (::service.isInitialized) service.warmArtwork(item.mediaMetadata.artworkUri)
        }
      }
    }

  private suspend fun resolveMediaItems(
    mediaItems: MutableList<MediaItem>,
    startIndex: Int,
    startPositionMs: Long,
  ): MediaItemsWithStartPosition = coroutineScope {
    val defaultResult = MediaItemsWithStartPosition(emptyList(), startIndex, startPositionMs)
    val requested = mediaItems.firstOrNull() ?: return@coroutineScope defaultResult
    if (requested.mediaId.isEmpty()) {
      return@coroutineScope try {
        voiceSearchQueue(requested.requestMetadata.searchQuery, requested.requestMetadata.extras)
          ?: defaultResult
      } catch (e: Exception) {
        reportException(e)
        defaultResult
      }
    }

    val path = requested.mediaId.split("/")
    when (path.firstOrNull()) {
      MusicService.YOUTUBE_ARTIST -> resolveYouTubeArtistItems(path, defaultResult)
      MusicService.PODCAST -> resolvePodcastItems(path, defaultResult)
      MusicService.HISTORY -> {
        val songId = path.getOrNull(1) ?: return@coroutineScope defaultResult
        val songs = recentlyPlayedSongs()
        MediaItemsWithStartPosition(
          songs.map { it.toMediaItem() },
          songs.indexOfFirst { it.id == songId }.takeIf { it != -1 } ?: 0,
          startPositionMs,
        )
      }
      MusicService.SONG -> {
        val songId = path.getOrNull(1) ?: return@coroutineScope defaultResult
        val allSongs = database.songsByCreateDateAsc().first()
        windowedQueue(
          allSongs.map { it.toMediaItem() },
          allSongs.indexOfFirst { it.id == songId },
          startPositionMs,
        )
      }
      MusicService.ARTIST -> {
        val songId = path.getOrNull(2) ?: return@coroutineScope defaultResult
        val artistId = path.getOrNull(1) ?: return@coroutineScope defaultResult
        val songs = database.artistSongsByCreateDateAsc(artistId).first()
        MediaItemsWithStartPosition(
          songs.map { it.toMediaItem() },
          songs.indexOfFirst { it.id == songId }.takeIf { it != -1 } ?: 0,
          startPositionMs,
        )
      }
      MusicService.ALBUM -> {
        val songId = path.getOrNull(2) ?: return@coroutineScope defaultResult
        val albumId = path.getOrNull(1) ?: return@coroutineScope defaultResult
        val albumWithSongs =
          database.albumWithSongs(albumId).first() ?: return@coroutineScope defaultResult
        MediaItemsWithStartPosition(
          albumWithSongs.songs.map { it.toMediaItem() },
          albumWithSongs.songs.indexOfFirst { it.id == songId }.takeIf { it != -1 } ?: 0,
          startPositionMs,
        )
      }
      MusicService.PLAYLIST -> {
        val songId = path.getOrNull(2) ?: return@coroutineScope defaultResult
        val playlistId = path.getOrNull(1) ?: return@coroutineScope defaultResult
        val songs = loadLibraryPlaylistSongs(playlistId)
        if (songId == MusicService.SHUFFLE_ACTION) {
          MediaItemsWithStartPosition(
            songs.shuffled().take(200).map { it.toMediaItem() },
            0,
            C.TIME_UNSET,
          )
        } else {
          windowedQueue(
            songs.map { it.toMediaItem() },
            songs.indexOfFirst { it.id == songId },
            startPositionMs,
          )
        }
      }
      MusicService.YOUTUBE_PLAYLIST -> resolveYouTubePlaylistItems(path, defaultResult)
      MusicService.SPOTIFY_PLAYLIST ->
        resolveSpotifyCollectionItems(path, defaultResult) { spotifyRepo.playlistSongs(it) }
      MusicService.SPOTIFY_SHOW ->
        resolveSpotifyCollectionItems(path, defaultResult) { spotifyRepo.showEpisodes(it) }
      MusicService.HOME_SECTION -> resolveHomeSectionItems(path, requested.mediaId, defaultResult)
      MusicService.HOME -> {
        val songs = resolveSuggestedPlayableItems()
        if (songs.isEmpty()) defaultResult
        else MediaItemsWithStartPosition(songs.shuffled(), 0, C.TIME_UNSET)
      }
      MusicService.SEARCH -> {
        val songId =
          voiceSearchResolver.searchSongId(requested.mediaId) ?: return@coroutineScope defaultResult
        val item =
          voiceSearchResolver.searchSongs[songId]?.toMediaItem()
            ?: database.song(songId).first()?.toMediaItem()
            ?: return@coroutineScope defaultResult
        MediaItemsWithStartPosition(listOf(item), 0, C.TIME_UNSET)
      }
      else -> defaultResult
    }
  }

  private fun windowedQueue(
    items: List<MediaItem>,
    rawIndex: Int,
    startPositionMs: Long,
  ): MediaItemsWithStartPosition {
    val index = rawIndex.takeIf { it != -1 } ?: 0
    val start = maxOf(0, index - 100)
    val end = minOf(items.size, index + 100)
    return MediaItemsWithStartPosition(items.subList(start, end), index - start, startPositionMs)
  }

  private suspend fun resolveYouTubeArtistItems(
    path: List<String>,
    defaultResult: MediaItemsWithStartPosition,
  ): MediaItemsWithStartPosition {
    val artistId = path.getOrNull(1) ?: return defaultResult
    val songId = path.getOrNull(2) ?: return defaultResult
    val songs =
      YouTube.artist(artistId)
        .getOrNull()
        ?.sections
        .orEmpty()
        .flatMap { with(voiceSearchResolver) { it.items.withHideSettings() } }
        .filterIsInstance<SongItem>()
        .distinctBy { it.id }
    val index = songs.indexOfFirst { it.id == songId }
    if (index == -1) return defaultResult
    return MediaItemsWithStartPosition(songs.map { it.toMediaItem() }, index, C.TIME_UNSET)
  }

  private suspend fun resolvePodcastItems(
    path: List<String>,
    defaultResult: MediaItemsWithStartPosition,
  ): MediaItemsWithStartPosition {
    val group = path.getOrNull(1) ?: return defaultResult
    val episodeId = path.getOrNull(2) ?: return defaultResult
    val episodes = podcastGroupEpisodes(group)
    val index = episodes.indexOfFirst { it.id == episodeId }
    if (index == -1) return defaultResult
    return MediaItemsWithStartPosition(episodes.map { it.toMediaItem() }, index, C.TIME_UNSET)
  }

  private suspend fun resolveYouTubePlaylistItems(
    path: List<String>,
    defaultResult: MediaItemsWithStartPosition,
  ): MediaItemsWithStartPosition {
    val songId = path.getOrNull(2) ?: return defaultResult
    val playlistId = path.getOrNull(1) ?: return defaultResult

    if (playlistId.startsWith("RD")) {
      val startId = songId.takeUnless { it == MusicService.SHUFFLE_ACTION }
      val radio = runCatching {
        YouTube.next(WatchEndpoint(videoId = startId, playlistId = playlistId)).getOrNull()?.items
      }
        .onFailure(::reportException)
        .getOrNull()
      if (!radio.isNullOrEmpty()) {
        val items = radio.map { it.toMediaItem() }
        return MediaItemsWithStartPosition(
          if (startId == null) items.shuffled() else items,
          if (startId == null) 0 else radio.indexOfFirst { it.id == startId }.coerceAtLeast(0),
          C.TIME_UNSET,
        )
      }
    }

    val songs =
      try {
        YouTube.playlist(playlistId).getOrNull()?.let { page ->
          (if (page.playlist.isPodcast) showEpisodes(page).withoutHiddenEpisodes().asReversed()
            else page.songs)
            .map { it.toMediaItem() }
        } ?: emptyList()
      } catch (e: Exception) {
        reportException(e)
        return defaultResult
      }

    return if (songId == MusicService.SHUFFLE_ACTION) {
      MediaItemsWithStartPosition(songs.shuffled(), 0, C.TIME_UNSET)
    } else {
      MediaItemsWithStartPosition(
        songs,
        songs.indexOfFirst { it.mediaId.endsWith(songId) }.takeIf { it != -1 } ?: 0,
        C.TIME_UNSET,
      )
    }
  }

  private suspend fun resolveSpotifyCollectionItems(
    path: List<String>,
    defaultResult: MediaItemsWithStartPosition,
    loader: suspend (String) -> List<SongItem>,
  ): MediaItemsWithStartPosition {
    val songId = path.getOrNull(2) ?: return defaultResult
    val collectionId = path.getOrNull(1) ?: return defaultResult
    val songs =
      loader(collectionId).map { item ->
        database.song(item.id).first()?.toMediaItem() ?: item.toMediaItem()
      }
    if (songs.isEmpty()) return defaultResult
    return if (songId == MusicService.SHUFFLE_ACTION) {
      MediaItemsWithStartPosition(songs.shuffled(), 0, C.TIME_UNSET)
    } else {
      MediaItemsWithStartPosition(
        songs,
        songs.indexOfFirst { it.mediaId.endsWith(songId) }.takeIf { it != -1 } ?: 0,
        C.TIME_UNSET,
      )
    }
  }

  private suspend fun resolveHomeSectionItems(
    path: List<String>,
    mediaId: String,
    defaultResult: MediaItemsWithStartPosition,
  ): MediaItemsWithStartPosition {
    val sectionId = path.getOrNull(1) ?: return defaultResult
    val songId = path.lastOrNull() ?: return defaultResult
    val sectionSongs =
      if (sectionId == MediaLibrarySpotifyRepository.SUGGESTED_SECTION_ID) {
        spotifyRepo.suggestedHomeSongs()
      } else {
        spotifyRepo.homeSectionSongs(sectionId)
      }
    val songs = sectionSongs.filter {
      it.mediaMetadata.isPlayable == true && !it.mediaId.endsWith(MusicService.SHUFFLE_ACTION)
    }
    if (songs.isEmpty()) return defaultResult
    val playable = songs.map { song ->
      val id = song.mediaId.substringAfterLast("/")
      database.song(id).first()?.toMediaItem() ?: song
    }
    return if (songId == MusicService.SHUFFLE_ACTION) {
      MediaItemsWithStartPosition(playable.shuffled(), 0, C.TIME_UNSET)
    } else {
      MediaItemsWithStartPosition(
        playable,
        playable.indexOfFirst { it.mediaId.endsWith(songId) }.takeIf { it != -1 } ?: 0,
        C.TIME_UNSET,
      )
    }
  }

  private suspend fun resolveSuggestedPlayableItems(): List<MediaItem> =
    spotifyRepo
      .suggestedHomeSongs()
      .filter {
        it.mediaMetadata.isPlayable == true && !it.mediaId.endsWith(MusicService.SHUFFLE_ACTION)
      }
      .map { song ->
        val id = song.mediaId.substringAfterLast("/")
        database.song(id).first()?.toMediaItem() ?: song
      }

  private fun songIdOf(mediaId: String): String =
    if (mediaId.startsWith("${MusicService.SEARCH}/")) {
      voiceSearchResolver.searchSongId(mediaId) ?: mediaId.substringAfterLast('/')
    } else {
      mediaId.substringAfterLast('/')
    }

  private suspend fun ensureSongInDatabase(mediaId: String): Song? {
    val songId = songIdOf(mediaId)
    database.song(songId).first()?.let {
      return it
    }
    withContext(Dispatchers.IO) { getMediaItem(mediaId) }
    return database.song(songId).first()
  }

  private suspend fun likeItem(mediaId: String): Boolean {
    val song = ensureSongInDatabase(mediaId) ?: return false
    service.toggleLike(song.id)
    return true
  }

  private suspend fun playItemNext(mediaId: String): Boolean {
    val item = ensureSongInDatabase(mediaId)?.toMediaItem() ?: return false
    withContext(Dispatchers.Main) { service.playNext(listOf(item)) }
    return true
  }

  private fun withAutomotiveArtworkIfNeeded(
    isAutomotive: Boolean,
    items: List<MediaItem>,
  ): List<MediaItem> = if (isAutomotive) withAutomotiveArtwork(items) else items

  private fun withAutomotiveArtwork(items: List<MediaItem>): List<MediaItem> = items.map {
    it.withAutomotiveArtworkUri(context)
  }

  private suspend fun podcastTab(): List<MediaItem> =
    with(itemFactory) {
      val continueTitle = context.getString(R.string.continue_listening)
      val followedTitle = context.getString(R.string.your_podcasts)
      val continuing =
        PodcastProgress.inProgress().take(PODCAST_GROUP_SIZE).map {
          it
            .toSongItem()
            .toLibraryMediaItem("${MusicService.PODCAST}/$PODCAST_CONTINUE")
            .withGroupTitle(continueTitle)
            .withSupportedCommands(MediaSessionConstants.ACTION_ITEM_DISMISS)
        }
      val followed =
        savedPodcasts().map {
          it
            .withGroupTitle(followedTitle)
            .withSupportedCommands(MediaSessionConstants.ACTION_ITEM_UNFOLLOW)
        }
      val newTitle = context.getString(R.string.new_episodes)
      val latest =
        newEpisodes().take(PODCAST_GROUP_SIZE).map {
          it.toLibraryMediaItem("${MusicService.PODCAST}/$PODCAST_NEW").withGroupTitle(newTitle)
        }
      spotifyRepo.ensurePodcastRecommendations()
      val spotifyShowItems =
        spotifyRepo.cachedPodcastShows
          .take(MediaLibrarySpotifyRepository.HOME_SHELF_PREVIEW_SIZE)
          .map { it.toBrowsableMediaItem().withGroupTitle(context.getString(R.string.podcast)) }
      val spotifyEpisodeItems =
        spotifyRepo.cachedPodcastEpisodes
          .take(MediaLibrarySpotifyRepository.HOME_SHELF_PREVIEW_SIZE)
          .map {
            it
              .toLibraryMediaItem("${MusicService.PODCAST}/$PODCAST_SPOTIFY_EPISODES")
              .withGroupTitle("Spotify Podcasts")
          }
      val recommended = spotifyShowItems + spotifyEpisodeItems
      if (recommended.isEmpty()) spotifyRepo.retryPodcastRecommendations()
      continuing + followed + latest + recommended
    }

  private suspend fun showEpisodes(page: PlaylistPage): List<SongItem> {
    var episodes = page.songs
    var continuation = page.songsContinuation
    while (continuation != null && episodes.size < SHOW_EPISODES_LIMIT) {
      val more = YouTube.playlistContinuation(continuation).getOrNull() ?: break
      episodes = episodes + more.songs
      continuation = more.continuation
    }
    val show = Artist(name = page.playlist.title, id = PodcastPage.showBrowseId(page.playlist.id))
    return episodes.map { if (it.artists.isEmpty()) it.copy(artists = listOf(show)) else it }
  }

  private suspend fun newEpisodes(): List<SongItem> {
    val showIds = savedPodcastIds().toSet()
    if (showIds.isEmpty()) return emptyList()
    val now = SystemClock.elapsedRealtime()
    if (
      showIds == newEpisodesShows &&
        cachedNewEpisodes.isNotEmpty() &&
        now - newEpisodesAtMs < PODCAST_RECOMMENDATIONS_TTL_MS
    ) {
      return cachedNewEpisodes
    }
    val wallNow = System.currentTimeMillis()
    val episodes =
      withTimeoutOrNull(HOME_FIRST_PAGE_TIMEOUT_MS) {
        coroutineScope {
          showIds
            .take(MAX_NEW_EPISODE_SHOWS)
            .map { id ->
              async(Dispatchers.IO) {
                YouTube.podcast(id).getOrNull()?.songs?.take(NEW_EPISODES_PER_SHOW).orEmpty()
              }
            }
            .awaitAll()
            .flatten()
            .sortedByDescending { EpisodeDates.parse(it.publishedText, wallNow) ?: 0L }
        }
      }
    if (!episodes.isNullOrEmpty()) {
      episodes.forEach(PodcastProgress::mergeRemote)
      cachedNewEpisodes = episodes
      newEpisodesAtMs = now
      newEpisodesShows = showIds
    } else if (showIds != newEpisodesShows) {
      cachedNewEpisodes = emptyList()
    }
    return cachedNewEpisodes
  }

  private suspend fun setShowFollowed(mediaId: String, followed: Boolean): Boolean {
    val showId = mediaId.substringAfterLast("/")
    val existing = database.playlistByBrowseId(showId).first()
    val page = if (existing == null) YouTube.podcast(showId).getOrNull()?.playlist else null
    if (existing == null && page == null) return false
    if (followed) podcastShows.add(showId)
    database.withTransaction {
      when {
        existing == null ->
          if (followed && page != null) {
            insert(
              PlaylistEntity(
                  name = page.title,
                  browseId = showId,
                  thumbnailUrl = page.thumbnail,
                  isEditable = false,
                )
                .toggleLike()
            )
          }
        (existing.playlist.bookmarkedAt != null) != followed ->
          update(existing.playlist.toggleLike())
      }
    }
    notifyChildrenChanged(MusicService.PODCAST)
    return true
  }

  private suspend fun podcastGroupEpisodes(group: String): List<SongItem> =
    when (group) {
      PODCAST_CONTINUE -> PodcastProgress.inProgress().map { it.toSongItem() }
      PODCAST_NEW -> newEpisodes()
      PODCAST_SPOTIFY_EPISODES -> {
        spotifyRepo.ensurePodcastRecommendations()
        spotifyRepo.cachedPodcastEpisodes
      }
      else -> emptyList()
    }

  private suspend fun savedPodcastIds(): List<String> {
    val ids = podcastShows.ids.value
    return database.playlistsByCreateDateAsc().first().mapNotNull { playlist ->
      playlist.playlist.browseId?.takeIf { it in ids && playlist.playlist.bookmarkedAt != null }
    }
  }

  private suspend fun savedPodcasts(): List<MediaItem> =
    with(itemFactory) {
      val ids = podcastShows.ids.value
      database.playlistsByCreateDateAsc().first().mapNotNull { playlist ->
        if (playlist.playlist.bookmarkedAt == null) return@mapNotNull null
        val browseId = playlist.playlist.browseId?.takeIf { it in ids } ?: return@mapNotNull null
        browsableMediaItem(
          "${MusicService.YOUTUBE_PLAYLIST}/$browseId",
          playlist.playlist.name,
          context.getString(R.string.podcast),
          (playlist.playlist.thumbnailUrl ?: playlist.thumbnails.firstOrNull())?.toUri(),
          MediaMetadata.MEDIA_TYPE_PODCAST,
          singleItemStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
        )
      }
    }

  private suspend fun recentlyPlayedSongs(): List<Song> =
    database.events().first().map { it.song }.distinctBy { it.id }.take(HISTORY_SIZE)

  private suspend fun historySongs(): List<MediaItem> =
    with(itemFactory) { recentlyPlayedSongs().map { it.toLibraryMediaItem(MusicService.HISTORY) } }

  private suspend fun getMediaItem(mediaId: String, isAutomotive: Boolean = false): MediaItem? =
    with(itemFactory) {
      val path = mediaId.split("/")
      val type = path.firstOrNull() ?: return null

      when (type) {
        MusicService.ROOT -> rootMediaItem()
        MusicService.HOME ->
          browsableMediaItem(
            MusicService.HOME,
            context.getString(R.string.home),
            context.getString(R.string.home_desc),
            drawableUri(R.drawable.home_filled),
            MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
            singleItemStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_CATEGORY_GRID_ITEM,
          )
        MusicService.HOME_SECTION -> {
          val sectionId = path.getOrNull(1) ?: return null
          if (path.size == 2) {
            spotifyRepo.homeSections().firstOrNull { it.mediaId == mediaId }
          } else {
            val songId = path.lastOrNull() ?: return null
            val parentId = mediaId.removeSuffix("/$songId")
            if (songId == MusicService.SHUFFLE_ACTION) {
              shuffleMediaItem(parentId)
            } else {
              database.song(songId).first()?.toLibraryMediaItem(parentId)
                ?: if (sectionId == MediaLibrarySpotifyRepository.SUGGESTED_SECTION_ID) {
                  spotifyRepo.suggestedHomeSongs().firstOrNull { it.mediaId.endsWith("/$songId") }
                } else null
            }
          }
        }
        MusicService.LIBRARY -> rootChildren().firstOrNull { it.mediaId == MusicService.LIBRARY }
        MusicService.PODCAST ->
          if (path.size == 1) {
            rootChildren().firstOrNull { it.mediaId == MusicService.PODCAST }
          } else {
            val episodeId = path.last()
            podcastGroupEpisodes(path[1])
              .firstOrNull { it.id == episodeId }
              ?.toLibraryMediaItem(mediaId.removeSuffix("/$episodeId"))
          }
        MusicService.HISTORY ->
          if (path.size == 1) libraryChildren().firstOrNull { it.mediaId == MusicService.HISTORY }
          else database.song(path[1]).first()?.toLibraryMediaItem(MusicService.HISTORY)
        MusicService.SONG ->
          if (path.size == 1) libraryChildren().first { it.mediaId == MusicService.SONG }
          else database.song(path[1]).first()?.toLibraryMediaItem(MusicService.SONG)
        MusicService.ARTIST -> {
          val artistId = path.getOrNull(1) ?: return null
          if (path.size == 2) {
            database.artist(artistId).first()?.let { artist ->
              browsableMediaItem(
                "${MusicService.ARTIST}/${artist.id}",
                artist.artist.name,
                context.resources.getQuantityString(
                  R.plurals.n_song,
                  artist.songCount,
                  artist.songCount,
                ),
                artist.artist.thumbnailUrl?.toUri(),
                MediaMetadata.MEDIA_TYPE_ARTIST,
                singleItemStyle = artistItemStyle(isAutomotive),
              )
            }
          } else {
            val songId = path.lastOrNull() ?: return null
            database.song(songId).first()?.toLibraryMediaItem("${MusicService.ARTIST}/$artistId")
          }
        }
        MusicService.ALBUM -> {
          val albumId = path.getOrNull(1) ?: return null
          if (path.size == 2) {
            database.album(albumId).first()?.let { album ->
              browsableMediaItem(
                "${MusicService.ALBUM}/${album.id}",
                album.album.title,
                album.artists.joinToString { it.name },
                album.album.thumbnailUrl?.toUri(),
                MediaMetadata.MEDIA_TYPE_ALBUM,
                singleItemStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
              )
            }
          } else {
            val songId = path.lastOrNull() ?: return null
            database.song(songId).first()?.toLibraryMediaItem("${MusicService.ALBUM}/$albumId")
          }
        }
        MusicService.PLAYLIST -> {
          val playlistId = path.getOrNull(1) ?: return null
          if (path.size == 2) playlistMediaItem(playlistId)
          else {
            val songId = path.lastOrNull() ?: return null
            val parentId = "${MusicService.PLAYLIST}/$playlistId"
            if (songId == MusicService.SHUFFLE_ACTION) shuffleMediaItem(parentId)
            else database.song(songId).first()?.toLibraryMediaItem(parentId)
          }
        }
        MusicService.SPOTIFY_PLAYLIST -> {
          val playlistId = path.getOrNull(1) ?: return null
          if (path.size == 2) spotifyRepo.playlistMediaItem(playlistId)
          else {
            val songId = path.lastOrNull() ?: return null
            val parentId = "${MusicService.SPOTIFY_PLAYLIST}/$playlistId"
            if (songId == MusicService.SHUFFLE_ACTION) shuffleMediaItem(parentId)
            else
              database.song(songId).first()?.toLibraryMediaItem(parentId)
                ?: spotifyRepo
                  .playlistSongs(playlistId)
                  .firstOrNull { it.id == songId }
                  ?.toLibraryMediaItem(parentId)
          }
        }
        MusicService.SPOTIFY_SHOW -> {
          val showId = path.getOrNull(1) ?: return null
          if (path.size == 2) spotifyRepo.showMediaItem(showId)
          else {
            val songId = path.lastOrNull() ?: return null
            val parentId = "${MusicService.SPOTIFY_SHOW}/$showId"
            if (songId == MusicService.SHUFFLE_ACTION) shuffleMediaItem(parentId)
            else
              database.song(songId).first()?.toLibraryMediaItem(parentId)
                ?: spotifyRepo
                  .showEpisodes(showId)
                  .firstOrNull { it.id == songId }
                  ?.toLibraryMediaItem(parentId)
          }
        }
        MusicService.YOUTUBE_PLAYLIST -> {
          val playlistId = path.getOrNull(1) ?: return null
          if (path.size == 2) youtubePlaylistMediaItem(playlistId)
          else {
            val songId = path.lastOrNull() ?: return null
            val parentId = "${MusicService.YOUTUBE_PLAYLIST}/$playlistId"
            if (songId == MusicService.SHUFFLE_ACTION) shuffleMediaItem(parentId)
            else
              database.song(songId).first()?.toLibraryMediaItem(parentId)
                ?: youtubePlaylistSongMediaItem(playlistId, songId)
          }
        }
        MusicService.SEARCH -> {
          val songId = voiceSearchResolver.searchSongId(mediaId) ?: return null
          val parentId = mediaId.removeSuffix("/$songId")
          database.song(songId).first()?.toLibraryMediaItem(parentId)
            ?: voiceSearchResolver.searchSongs[songId]?.toLibraryMediaItem(parentId)
        }
        else -> database.song(mediaId).first()?.toMediaItem()
      }
    }

  private suspend fun playlistMediaItem(playlistId: String): MediaItem? =
    with(itemFactory) {
      when (playlistId) {
        PlaylistEntity.LIKED_PLAYLIST_ID -> likedSongsMediaItem(database.likedSongsCount().first())
        PlaylistEntity.DOWNLOADED_PLAYLIST_ID ->
          downloadedSongsMediaItem(downloadUtil.downloads.value.size)
        else -> database.playlist(playlistId).first()?.toBrowsableMediaItem()
      }
    }

  private suspend fun youtubePlaylistMediaItem(playlistId: String): MediaItem =
    with(itemFactory) {
      try {
        YouTube.playlist(playlistId).getOrNull()?.playlist?.toBrowsableMediaItem()
      } catch (e: Exception) {
        reportException(e)
        null
      }
        ?: browsableMediaItem(
          "${MusicService.YOUTUBE_PLAYLIST}/$playlistId",
          playlistId,
          "YouTube Music",
          null,
          MediaMetadata.MEDIA_TYPE_PLAYLIST,
          singleItemStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
        )
    }

  private suspend fun youtubePlaylistSongMediaItem(playlistId: String, songId: String): MediaItem? =
    with(itemFactory) {
      try {
        val item =
          YouTube.playlist(playlistId).getOrNull()?.songs?.firstOrNull { it.id == songId }
            ?: return null
        runCatching { database.query { insert(item.toMediaMetadata()) } }
        item.toLibraryMediaItem("${MusicService.YOUTUBE_PLAYLIST}/$playlistId")
      } catch (e: Exception) {
        reportException(e)
        null
      }
    }

  private fun List<SongItem>.withoutHiddenEpisodes(): List<SongItem> =
    if (context.dataStore.get(PodcastHidePlayedKey, false)) {
      filterNot { PodcastProgress.get(it.id)?.finished == true }
    } else {
      this
    }

  private companion object {
    const val HOME_FIRST_PAGE_TIMEOUT_MS = 10_000L
    const val LIVE_UPDATE_DEBOUNCE_MS = 2_000L
    const val PODCAST_CONTINUE = "continue"
    const val PODCAST_NEW = "new"
    const val PODCAST_SPOTIFY_EPISODES = "spotify_episodes"
    const val MAX_NEW_EPISODE_SHOWS = 10
    const val NEW_EPISODES_PER_SHOW = 3
    const val SHOW_EPISODES_LIMIT = 100
    const val PODCAST_GROUP_SIZE = 5
    const val PODCAST_RECOMMENDATIONS_TTL_MS = 30 * 60 * 1000L
    const val HISTORY_SIZE = 50

    val AUTHORIZED_CUSTOM_COMMANDS =
      listOf(
        MediaSessionConstants.CommandToggleLike,
        MediaSessionConstants.CommandToggleStartRadio,
        MediaSessionConstants.CommandToggleLibrary,
        MediaSessionConstants.CommandToggleShuffle,
        MediaSessionConstants.CommandToggleRepeatMode,
        MediaSessionConstants.CommandItemLike,
        MediaSessionConstants.CommandItemPlayNext,
        MediaSessionConstants.CommandItemDismiss,
        MediaSessionConstants.CommandItemFollow,
        MediaSessionConstants.CommandItemUnfollow,
        MediaSessionConstants.CommandEpisodeSkipBack,
        MediaSessionConstants.CommandEpisodeSkipForward,
        MediaSessionConstants.CommandEpisodeSpeed,
      )

    val TOGGLE_ACTIONS =
      setOf(
        MediaSessionConstants.ACTION_TOGGLE_LIKE,
        MediaSessionConstants.ACTION_TOGGLE_START_RADIO,
        MediaSessionConstants.ACTION_TOGGLE_LIBRARY,
        MediaSessionConstants.ACTION_TOGGLE_SHUFFLE,
        MediaSessionConstants.ACTION_TOGGLE_REPEAT_MODE,
        MediaSessionConstants.ACTION_EPISODE_SKIP_BACK,
        MediaSessionConstants.ACTION_EPISODE_SKIP_FORWARD,
        MediaSessionConstants.ACTION_EPISODE_SPEED,
      )

    val ITEM_ACTIONS =
      setOf(
        MediaSessionConstants.ACTION_ITEM_LIKE,
        MediaSessionConstants.ACTION_ITEM_PLAY_NEXT,
        MediaSessionConstants.ACTION_ITEM_DISMISS,
        MediaSessionConstants.ACTION_ITEM_FOLLOW,
        MediaSessionConstants.ACTION_ITEM_UNFOLLOW,
      )

    val EPISODE_PLAYER_COMMANDS =
      setOf(
        MediaSessionConstants.ACTION_EPISODE_SKIP_BACK,
        MediaSessionConstants.ACTION_EPISODE_SKIP_FORWARD,
        MediaSessionConstants.ACTION_EPISODE_SPEED,
      )
  }
}
