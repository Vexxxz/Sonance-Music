package vex.sonance.app.constants

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import java.time.LocalDateTime
import java.time.ZoneOffset

val IsFirstRunKey = booleanPreferencesKey("isFirstRun")
val DataSaverEnabledKey = booleanPreferencesKey("dataSaverEnabled")
val SpotifySpDcKey = stringPreferencesKey("spotify_sp_dc")
val SpotifySpKeyKey = stringPreferencesKey("spotify_sp_key")
val SpotifyAccountNameKey = stringPreferencesKey("spotify_account_name")
val SpotifyAccountAvatarUrlKey = stringPreferencesKey("spotify_account_avatar_url")
val SpotifyAccessTokenKey = stringPreferencesKey("spotify_access_token")
val SpotifyAccessTokenExpiresAtKey = longPreferencesKey("spotify_access_token_expires_at")
val EnableDynamicIconKey = booleanPreferencesKey("enableDynamicIcon")
val EnableLegacyIconKey = booleanPreferencesKey("enableLegacyIcon")
val AppIconTypeKey = stringPreferencesKey("app_icon_type")

val EnableHighRefreshRateKey = booleanPreferencesKey("enableHighRefreshRate")
val EnableHapticsKey = booleanPreferencesKey("enableHaptics")
val HapticIntensityKey = stringPreferencesKey("haptic_intensity")
val EnableClickHapticsKey = booleanPreferencesKey("enable_click_haptics")
val EnableLongPressHapticsKey = booleanPreferencesKey("enable_long_press_haptics")
val EnableScrollEdgeHapticsKey = booleanPreferencesKey("enable_scroll_edge_haptics")
val EnableSliderHapticsKey = booleanPreferencesKey("enable_slider_haptics")

enum class HapticIntensity(val label: String, val scaleFactor: Float) {
  LIGHT("Light", 0.4f),
  MEDIUM("Medium", 0.75f),
  STRONG("Strong", 1.0f);

  companion object {
    fun fromName(name: String?): HapticIntensity =
      entries.find { it.name.equals(name, ignoreCase = true) } ?: MEDIUM
  }
}

val DynamicThemeKey = booleanPreferencesKey("dynamicTheme")
val SelectedThemeColorKey = intPreferencesKey("selectedThemeColor")
val SonanceThemeKey = stringPreferencesKey("sonance_theme_preset")
val SonanceCardStyleKey = stringPreferencesKey("sonance_card_style")

enum class SonanceCardStyle(val displayName: String, val description: String) {
  OUTLINED("Outlined", "Garis tepi rapi dan tegas"),
  LIQUID_GLASS("Liquid Glass", "Efek kaca cair yang membiaskan latar"),
  FLAT("Polos", "Simpel dan bersih tanpa bingkai");

  companion object {
    fun fromName(name: String?): SonanceCardStyle =
      when {
        name.equals("FROSTED_GLASS", ignoreCase = true) -> LIQUID_GLASS
        else -> entries.find { it.name.equals(name, ignoreCase = true) } ?: OUTLINED
      }
  }
}

val DarkModeKey = stringPreferencesKey("darkMode")
val PureBlackKey = booleanPreferencesKey("pureBlack")
val PureBlackMiniPlayerKey = booleanPreferencesKey("pureBlackMiniPlayer")
val IsMonochromeThemeKey = booleanPreferencesKey("is_monochrome_theme")
val MiniPlayerOutlineKey = booleanPreferencesKey("miniPlayerOutline")
val DensityScaleKey = floatPreferencesKey("density_scale_factor")
val CustomDensityScaleKey = floatPreferencesKey("custom_density_scale_value")
val SonanceWrappedBannerDismissedKey = booleanPreferencesKey("sonance_wrapped_banner_dismissed_2026")

enum class DensityScale(val value: Float, val label: String) {
  NATIVE(1.0f, "Native (100%)"),
  SLIGHTLY_COMPACT(0.85f, "Slightly Compact (85%)"),
  COMPACT(0.75f, "Compact (75%)"),
  VERY_COMPACT(0.65f, "Very Compact (65%)"),
  ULTRA_COMPACT(0.55f, "Ultra Compact (55%)");

  companion object {
    fun fromValue(value: Float): DensityScale = entries.find { it.value == value } ?: NATIVE
  }
}

val DefaultOpenTabKey = stringPreferencesKey("defaultOpenTab")
val SlimNavBarKey = booleanPreferencesKey("slimNavBar")
val GridItemsSizeKey = stringPreferencesKey("gridItemSize")
val SliderStyleKey = stringPreferencesKey("sliderStyle")
val SquigglySliderKey = booleanPreferencesKey("squigglySlider")
val WavyPlayPauseKey = booleanPreferencesKey("wavyPlayPause")
val SwipeToSongKey = booleanPreferencesKey("SwipeToSong")
val SwipeToRemoveSongKey = booleanPreferencesKey("SwipeToRemoveSong")
val UseNewPlayerDesignKey = booleanPreferencesKey("useNewPlayerDesign")
val UseNewMiniPlayerDesignKey = booleanPreferencesKey("useNewMiniPlayerDesign")
val ShowCodecOnPlayerKey = booleanPreferencesKey("showCodecOnPlayer")
val HidePlayerSliderKey = booleanPreferencesKey("hidePlayerSlider")
val HidePlayerThumbnailKey = booleanPreferencesKey("hidePlayerThumbnail")
val ThumbnailCornerRadiusKey = floatPreferencesKey("thumbnailCornerRadius")
val CropAlbumArtKey = booleanPreferencesKey("cropAlbumArt")
val SeekExtraSeconds = booleanPreferencesKey("seekExtraSeconds")
val VarispeedKey = booleanPreferencesKey("varispeed")

val PauseOnMute = booleanPreferencesKey("pauseOnMute")
val ResumeOnBluetoothConnectKey = booleanPreferencesKey("resumeOnBluetoothConnect")
val AutoplayOnAutomotiveConnectKey = booleanPreferencesKey("autoplayOnAutomotiveConnect")
val KeepScreenOn = booleanPreferencesKey("keepScreenOn")
val DeveloperModeKey = booleanPreferencesKey("developerMode")

enum class SliderStyle {
  DEFAULT,
  WAVY,
  SLIM,
}

const val SYSTEM_DEFAULT = "SYSTEM_DEFAULT"
val AppLanguageKey = stringPreferencesKey("appLanguage")
val ContentLanguageKey = stringPreferencesKey("contentLanguage")
val ContentCountryKey = stringPreferencesKey("contentCountry")
val EnableKugouKey = booleanPreferencesKey("enableKugou")
val FetchFasterLyricsKey = booleanPreferencesKey("fetchFasterLyrics")

val EnableLrcLibKey = booleanPreferencesKey("enableLrclib")
val EnableBetterLyricsKey = booleanPreferencesKey("enableBetterLyrics")
val EnableSimpMusicKey = booleanPreferencesKey("enableSimpMusic")
val EnableYouLyPlusKey = booleanPreferencesKey("enableYouLyPlus")
val EnablePaxsenixKey = booleanPreferencesKey("enablePaxsenix")
val HideExplicitKey = booleanPreferencesKey("hideExplicit")
val SponsorBlockEnabledKey = booleanPreferencesKey("sponsor_block_enabled")
val HideVideoSongsKey = booleanPreferencesKey("hideVideoSongs")
val HideYoutubeShortsKey = booleanPreferencesKey("hideYoutubeShorts")
val ShowArtistDescriptionKey = booleanPreferencesKey("showArtistDescription")
val ShowArtistSubscriberCountKey = booleanPreferencesKey("showArtistSubscriberCount")
val ShowMonthlyListenersKey = booleanPreferencesKey("showMonthlyListeners")
val ShowArtistVideoKey = booleanPreferencesKey("showArtistVideo")
val ShowArtistBackgroundVideoKey = booleanPreferencesKey("showArtistBackgroundVideo")
val ProxyEnabledKey = booleanPreferencesKey("proxyEnabled")
val ProxyUrlKey = stringPreferencesKey("proxyUrl")
val ProxyTypeKey = stringPreferencesKey("proxyType")
val ProxyUsernameKey = stringPreferencesKey("proxyUsername")
val ProxyPasswordKey = stringPreferencesKey("proxyPassword")
val YtmSyncKey = booleanPreferencesKey("ytmSync")
val SelectedYtmPlaylistsKey = stringPreferencesKey("selectedYtmPlaylists")

val ShowAudioFallbackToastKey = booleanPreferencesKey("show_audio_fallback_toast")
val AudioQualityKey = stringPreferencesKey("audioQuality")
val AudioQualityWifiKey = stringPreferencesKey("audioQualityWifi")
val AudioQualityCellularKey = stringPreferencesKey("audioQualityCellular")
val IpVersionKey = stringPreferencesKey("ipVersion")

enum class AudioQuality(
  val maxKbps: Int,
  val label: String,
  val detail: String,
  val hourly: String,
) {
  AUTO(Int.MAX_VALUE, "Auto", "Adaptif sesuai koneksi", "Variabel"),
  LOW(64, "Low (64 kbps)", "~64 kbps · Hemat data", "29 MB/hr"),
  MEDIUM(160, "Standard (~130 kbps)", "~130 kbps Opus (YouTube Music)", "60 MB/hr"),
  HIGH(320, "High (256 kbps)", "256 kbps (Perlu Ekstensi)", "115 MB/hr"),
  LOSSLESS(Int.MAX_VALUE, "Lossless", "FLAC / ALAC Bit-Exact (Perlu Ekstensi)", "300+ MB/hr"),
  OPUS(160, "Opus (~130 kbps)", "~130 kbps Opus standar", "60 MB/hr");

  fun permitsLossless(): Boolean = this == LOSSLESS || this == AUTO

  fun permitsHigh(): Boolean = this == LOSSLESS || this == AUTO || this == HIGH

  fun permitsAddons(): Boolean = this == LOSSLESS || this == AUTO || this == HIGH
}

val DownloadQualityKey = stringPreferencesKey("downloadQuality")

enum class DownloadQuality {
  YOUTUBE
}

val DownloadOnWifiOnlyKey = booleanPreferencesKey("downloadOnWifiOnly")
val DownloadWithMetadataKey = booleanPreferencesKey("downloadWithMetadata")

val AudioOffload = booleanPreferencesKey("enableOffload")

val SpatialAudioKey = booleanPreferencesKey("spatialAudio")

val AudioLoudnessPresetKey = stringPreferencesKey("audioLoudnessPreset")

enum class AudioLoudnessPreset(val gainOffsetMb: Int) {
  QUIET(-600),
  NORMAL(0),
  LOUD(300),
  AGGRESSIVE(700),
}

enum class PlaybackEngine {
  POTOKEN,
  BRAVEPIPE,
  AUTO,
}

val PlaybackEngineKey = stringPreferencesKey("playbackEngine")
val ShowSeekButtonsKey = booleanPreferencesKey("showSeekButtons")
val PersistentQueueKey = booleanPreferencesKey("persistentQueue")
val PersistentShuffleAcrossQueuesKey = booleanPreferencesKey("persistentShuffleAcrossQueues")
val RememberShuffleAndRepeatKey = booleanPreferencesKey("rememberShuffleAndRepeat")
val ShuffleModeKey = booleanPreferencesKey("shuffleMode")
val SkipSilenceKey = booleanPreferencesKey("skipSilence")
val SkipSilenceInstantKey = booleanPreferencesKey("skipSilenceInstant")
val AudioNormalizationKey = booleanPreferencesKey("audioNormalization")
val AutoLoadMoreKey = booleanPreferencesKey("autoLoadMore")
val DisableLoadMoreWhenRepeatAllKey = booleanPreferencesKey("disableLoadMoreWhenRepeatAll")
val AutoDownloadOnLikeKey = booleanPreferencesKey("autoDownloadOnLike")
val SimilarContent = booleanPreferencesKey("similarContent")
val AutoSkipNextOnErrorKey = booleanPreferencesKey("autoSkipNextOnError")
val StopMusicOnTaskClearKey = booleanPreferencesKey("stopMusicOnTaskClear")
val ShufflePlaylistFirstKey = booleanPreferencesKey("shufflePlaylistFirst")
val PreventDuplicateTracksInQueueKey = booleanPreferencesKey("preventDuplicateTracksInQueue")
val CrossfadeEnabledKey = booleanPreferencesKey("crossfadeEnabled")
val CrossfadeDurationKey = floatPreferencesKey("crossfadeDuration")
val CrossfadeGaplessKey = booleanPreferencesKey("crossfadeGapless")
val AutomixCrossfadeKey = booleanPreferencesKey("automixCrossfade")
val AutomixDebugOverlayKey = booleanPreferencesKey("automixDebugOverlay")

val MaxImageCacheSizeKey = intPreferencesKey("maxImageCacheSize")
val MaxSongCacheSizeKey = intPreferencesKey("maxSongCacheSize")
val ExportDirectoryUriKey = stringPreferencesKey("exportDirectoryUri")
val ExportingSongIdsKey = stringPreferencesKey("exportingSongIds")
val ExportedSongIdsKey = stringPreferencesKey("exportedSongIds")
// Comma-separated "songId:percent" pairs, e.g. "abc:42,def:87"
val ExportProgressKey = stringPreferencesKey("exportProgress")
val EnableExportAsMp3Key = booleanPreferencesKey("enableExportAsMp3")
val AutoBackupEnabledKey = booleanPreferencesKey("auto_backup_enabled")
val AutoBackupDirectoryUriKey = stringPreferencesKey("auto_backup_directory_uri")
val AutoBackupLastTimestampKey = longPreferencesKey("auto_backup_last_timestamp")

val PauseListenHistoryKey = booleanPreferencesKey("pauseListenHistory")
/** Whether podcast shows leave out the episodes already played (phone and Android Auto). */
val PodcastHidePlayedKey = booleanPreferencesKey("podcastHidePlayed")
val PauseSearchHistoryKey = booleanPreferencesKey("pauseSearchHistory")
val DisableScreenshotKey = booleanPreferencesKey("disableScreenshot")

val EnableGoogleCastKey = booleanPreferencesKey("enableGoogleCast")

val ListenTogetherServerUrlKey = stringPreferencesKey("listenTogetherServerUrl")
val ListenTogetherUsernameKey = stringPreferencesKey("listenTogetherUsername")
val EnableListenTogetherKey = booleanPreferencesKey("enableListenTogether")
val ListenTogetherAutoApprovalKey = booleanPreferencesKey("listenTogetherAutoApproval")
val ListenTogetherSyncVolumeKey = booleanPreferencesKey("listenTogetherSyncVolume")
val ListenTogetherSmartResyncKey = booleanPreferencesKey("listenTogetherSmartResync")
val ListenTogetherBlockedUsersKey = stringPreferencesKey("listenTogetherBlockedUsers")
val ListenTogetherInTopBarKey = booleanPreferencesKey("listenTogetherInTopBar")

val ListenTogetherSessionTokenKey = stringPreferencesKey("listenTogetherSessionToken")
val ListenTogetherRoomCodeKey = stringPreferencesKey("listenTogetherRoomCode")
val ListenTogetherUserIdKey = stringPreferencesKey("listenTogetherUserId")
val ListenTogetherIsHostKey = booleanPreferencesKey("listenTogetherIsHost")
val ListenTogetherSessionTimestampKey = longPreferencesKey("listenTogetherSessionTimestamp")

val LastFMSessionKey = stringPreferencesKey("lastfmSession")
val LastFMUsernameKey = stringPreferencesKey("lastfmUsername")
val EnableLastFMScrobblingKey = booleanPreferencesKey("lastfmScrobblingEnable")
val LastFMUseNowPlaying = booleanPreferencesKey("lastfmUseNowPlaying")

val LastFMUseSendLikes = booleanPreferencesKey("lastfmUseSendLikes")

val ScrobbleDelayPercentKey = floatPreferencesKey("scrobbleDelayPercent")
val ScrobbleMinSongDurationKey = intPreferencesKey("scrobbleMinSongDuration")
val ScrobbleDelaySecondsKey = intPreferencesKey("scrobbleDelaySeconds")

val ChipSortTypeKey = stringPreferencesKey("chipSortType")
val SongSortTypeKey = stringPreferencesKey("songSortType")
val SongSortDescendingKey = booleanPreferencesKey("songSortDescending")
val DownloadedSongSortTypeKey = stringPreferencesKey("downloadedSongSortType")
val DownloadedSongSortDescendingKey = booleanPreferencesKey("downloadedSongSortDescending")
val PlaylistSongSortTypeKey = stringPreferencesKey("playlistSongSortType")
val PlaylistSongSortDescendingKey = booleanPreferencesKey("playlistSongSortDescending")
val AutoPlaylistSongSortTypeKey = stringPreferencesKey("autoPlaylistSongSortType")
val AutoPlaylistSongSortDescendingKey = booleanPreferencesKey("autoPlaylistSongSortDescending")
val ArtistSortTypeKey = stringPreferencesKey("artistSortType")
val ArtistSortDescendingKey = booleanPreferencesKey("artistSortDescending")
val AlbumSortTypeKey = stringPreferencesKey("albumSortType")
val AlbumSortDescendingKey = booleanPreferencesKey("albumSortDescending")
val PlaylistSortTypeKey = stringPreferencesKey("playlistSortType")
val PlaylistSortDescendingKey = booleanPreferencesKey("playlistSortDescending")
val AddToPlaylistSortTypeKey = stringPreferencesKey("addToPlaylistSortType")
val AddToPlaylistSortDescendingKey = booleanPreferencesKey("addToPlaylistSortDescending")
val ArtistSongSortTypeKey = stringPreferencesKey("artistSongSortType")
val ArtistSongSortDescendingKey = booleanPreferencesKey("artistSongSortDescending")
val MixSortTypeKey = stringPreferencesKey("mixSortType")
val MixSortDescendingKey = booleanPreferencesKey("albumSortDescending")

val LocalSongsMinDurationSecondsKey = intPreferencesKey("local_songs_min_duration_seconds")
val LocalSongsExcludedFoldersKey = stringSetPreferencesKey("local_songs_excluded_folders")
val LocalSongsIncludedFoldersKey = stringSetPreferencesKey("local_songs_included_folders")
val LocalSongsFolderFilterModeKey = stringPreferencesKey("local_songs_folder_filter_mode")
val LocalStorageDirsKey = stringSetPreferencesKey("local_storage_dirs")
val DiscordTokenKey = stringPreferencesKey("discord_token")
val DiscordRefreshTokenKey = stringPreferencesKey("discord_refresh_token")
val DiscordTokenExpiresAtKey = longPreferencesKey("discord_token_expires_at")
val DiscordNameKey = stringPreferencesKey("discord_name")
val DiscordUsernameKey = stringPreferencesKey("discord_username")
val DiscordAvatarUrlKey = stringPreferencesKey("discord_avatar_url")
val EnableDiscordRPCKey = booleanPreferencesKey("enable_discord_rpc")
val DiscordShowWhenPausedKey = booleanPreferencesKey("discord_show_when_paused")
val DiscordPresenceStatusKey = stringPreferencesKey("discord_presence_status")
val DiscordActivityTypeKey = stringPreferencesKey("discord_activity_type")
val DiscordActivityNameKey = stringPreferencesKey("discord_activity_name")
val DiscordActivityDetailsKey = stringPreferencesKey("discord_activity_details")
val DiscordActivityStateKey = stringPreferencesKey("discord_activity_state")
val DiscordActivityPlatformKey = stringPreferencesKey("discord_activity_platform")
val DiscordLargeImageTypeKey = stringPreferencesKey("discord_large_image_type")
val DiscordLargeImageCustomUrlKey = stringPreferencesKey("discord_large_image_custom_url")

val DiscordSmallImageTypeKey = stringPreferencesKey("discord_small_image_type")
val DiscordSmallImageCustomUrlKey = stringPreferencesKey("discord_small_image_custom_url")
val DiscordActivityButton1EnabledKey = booleanPreferencesKey("discord_activity_button1_enabled")
val DiscordActivityButton1LabelKey = stringPreferencesKey("discord_activity_button1_label")
val DiscordActivityButton1UrlSourceKey = stringPreferencesKey("discord_activity_button1_url_source")
val DiscordActivityButton1CustomUrlKey = stringPreferencesKey("discord_activity_button1_custom_url")
val DiscordActivityButton2EnabledKey = booleanPreferencesKey("discord_activity_button2_enabled")
val DiscordActivityButton2LabelKey = stringPreferencesKey("discord_activity_button2_label")
val DiscordActivityButton2UrlSourceKey = stringPreferencesKey("discord_activity_button2_url_source")
val DiscordActivityButton2CustomUrlKey = stringPreferencesKey("discord_activity_button2_custom_url")
val LocalSongsSortTypeKey = stringPreferencesKey("local_songs_sort_type")
val LocalSongsSortDescendingKey = booleanPreferencesKey("local_songs_sort_descending")

val SongFilterKey = stringPreferencesKey("songFilter")
val ArtistFilterKey = stringPreferencesKey("artistFilter")
val AlbumFilterKey = stringPreferencesKey("albumFilter")

val LastLikeSongSyncKey = longPreferencesKey("last_like_song_sync")
val LastLibSongSyncKey = longPreferencesKey("last_library_song_sync")
val LastAlbumSyncKey = longPreferencesKey("last_album_sync")
val LastArtistSyncKey = longPreferencesKey("last_artist_sync")
val LastPlaylistSyncKey = longPreferencesKey("last_playlist_sync")
val LastFullSyncKey = longPreferencesKey("last_full_sync")

const val SYNC_COOLDOWN = 30 * 60L

val ArtistViewTypeKey = stringPreferencesKey("artistViewType")
val AlbumViewTypeKey = stringPreferencesKey("albumViewType")
val PlaylistViewTypeKey = stringPreferencesKey("playlistViewType")

val PlaylistEditLockKey = booleanPreferencesKey("playlistEditLock")
val QuickPicksKey = stringPreferencesKey("discover")
val PreferredLyricsProviderKey = stringPreferencesKey("lyricsProvider")
val LyricsProviderOrderKey = stringPreferencesKey("lyricsProviderOrder")
val QueueEditLockKey = booleanPreferencesKey("queueEditLockV2")
val RandomizeHomeOrderKey = booleanPreferencesKey("randomizeHomeOrder")
val AlbumCanvasEnabledKey = booleanPreferencesKey("albumCanvasEnabled")

val ShowLikedPlaylistKey = booleanPreferencesKey("show_liked_playlist")
val ShowDownloadedPlaylistKey = booleanPreferencesKey("show_downloaded_playlist")
val ShowExportedPlaylistKey = booleanPreferencesKey("show_exported_playlist")
val ShowTopPlaylistKey = booleanPreferencesKey("show_top_playlist")
val ShowBottomPlaylistKey = booleanPreferencesKey("show_bottom_playlist")
val ShowCachedPlaylistKey = booleanPreferencesKey("show_cached_playlist")
val ShowUploadedPlaylistKey = booleanPreferencesKey("show_uploaded_playlist")
val EnablePlayerSwipeKey = booleanPreferencesKey("enable_player_swipe")
val ShowSpeedDialKey = booleanPreferencesKey("showSpeedDial")
val ShowCommentButtonKey = booleanPreferencesKey("show_comment_button")

val PreferExtensionAudioKey = booleanPreferencesKey("prefer_extension_audio")

enum class LibraryViewType {
  LIST,
  GRID;

  fun toggle() =
    when (this) {
      LIST -> GRID
      GRID -> LIST
    }
}

enum class SongFilter {
  LIBRARY,
  LIKED,
  DOWNLOADED,
  UPLOADED,
  EXPORTED,
}

enum class ArtistFilter {
  LIBRARY,
  LIKED,
}

enum class AlbumFilter {
  LIBRARY,
  LIKED,
  UPLOADED,
}

enum class SongSortType {
  CREATE_DATE,
  NAME,
  ARTIST,
  PLAY_TIME,
}

enum class PlaylistSongSortType {
  CUSTOM,
  CREATE_DATE,
  NAME,
  ARTIST,
  PLAY_TIME,
}

enum class AutoPlaylistSongSortType {
  CREATE_DATE,
  NAME,
  ARTIST,
  PLAY_TIME,
}

enum class ArtistSortType {
  CREATE_DATE,
  NAME,
  SONG_COUNT,
  PLAY_TIME,
}

enum class ArtistSongSortType {
  CREATE_DATE,
  NAME,
  PLAY_TIME,
}

enum class AlbumSortType {
  CREATE_DATE,
  NAME,
  ARTIST,
  YEAR,
  SONG_COUNT,
  LENGTH,
  PLAY_TIME,
}

enum class PlaylistSortType {
  CREATE_DATE,
  NAME,
  SONG_COUNT,
  LAST_UPDATED,
}

enum class MixSortType {
  CREATE_DATE,
  NAME,
  LAST_UPDATED,
}

enum class GridItemSize {
  BIG,
  SMALL,
}

enum class MyTopFilter {
  ALL_TIME,
  DAY,
  WEEK,
  MONTH,
  YEAR;

  fun toTimeMillis(): Long =
    when (this) {
      DAY -> LocalDateTime.now().minusDays(1).toInstant(ZoneOffset.UTC).toEpochMilli()
      WEEK -> LocalDateTime.now().minusWeeks(1).toInstant(ZoneOffset.UTC).toEpochMilli()
      MONTH -> LocalDateTime.now().minusMonths(1).toInstant(ZoneOffset.UTC).toEpochMilli()
      YEAR -> LocalDateTime.now().minusMonths(12).toInstant(ZoneOffset.UTC).toEpochMilli()
      ALL_TIME -> 0
    }
}

enum class QuickPicks {
  QUICK_PICKS,
  LAST_LISTEN,
}

enum class PreferredLyricsProvider {
  LRCLIB,
  KUGOU,
  BETTER_LYRICS,
  SIMPMUSIC,
  YOULYPLUS,
  PAXSENIX,
  UNISON,
}

enum class PlayerButtonsStyle {
  DEFAULT,
  PRIMARY,
  TERTIARY,
  MINIMAL,
}

enum class PlayerBackgroundStyle {
  DEFAULT,
  GRADIENT,
  BLUR,
  GLOW_ANIMATED,
  APPLE_MUSIC,
  LIVE_MESH,
  LIQUID_GLASS,
}

val TopSize = stringPreferencesKey("topSize")
val HistoryDuration = floatPreferencesKey("historyDuration")

val PlayerButtonsStyleKey = stringPreferencesKey("player_buttons_style")
val PlayerBackgroundStyleKey = stringPreferencesKey("playerBackgroundStyle")
val MiniPlayerBackgroundStyleKey = stringPreferencesKey("miniPlayerBackgroundStyle")
val ShowLyricsKey = booleanPreferencesKey("showLyrics")
val ShowLyricsOnPlayerKey = booleanPreferencesKey("showLyricsOnPlayer")
val SwipeLyricsKey = booleanPreferencesKey("swipeLyrics")
val EnableLyricsThumbnailPlayPauseKey = booleanPreferencesKey("enableLyricsThumbnailPlayPause")
val LyricsTextPositionKey = stringPreferencesKey("lyricsTextPosition")
val LyricsClickKey = booleanPreferencesKey("lyricsClick")
val LyricsScrollKey = booleanPreferencesKey("lyricsScrollKey")
val LyricsRomanizeJapaneseKey = booleanPreferencesKey("lyricsRomanizeJapanese")
val LyricsRomanizeKoreanKey = booleanPreferencesKey("lyricsRomanizeKorean")
val LyricsRomanizeChineseKey = booleanPreferencesKey("lyricsRomanizeChinese")
val LyricsRomanizeRussianKey = booleanPreferencesKey("lyricsRomanizeRussian")
val LyricsRomanizeUkrainianKey = booleanPreferencesKey("lyricsRomanizeUkrainian")
val LyricsRomanizeSerbianKey = booleanPreferencesKey("lyricsRomanizeSerbian")
val LyricsRomanizeBulgarianKey = booleanPreferencesKey("lyricsRomanizeBulgarian")
val LyricsRomanizeBelarusianKey = booleanPreferencesKey("lyricsRomanizeBelarusian")
val LyricsRomanizeKyrgyzKey = booleanPreferencesKey("lyricsRomanizeKyrgyz")
val LyricsRomanizeMacedonianKey = booleanPreferencesKey("lyricsRomanizeMacedonian")
val LyricsRomanizeHindiKey = booleanPreferencesKey("lyricsRomanizeHindi")
val LyricsRomanizePunjabiKey = booleanPreferencesKey("lyricsRomanizePunjabi")
val LyricsRomanizeAsMainKey = booleanPreferencesKey("lyricsRomanizeAsMain")
val LyricsRomanizeCyrillicByLineKey = booleanPreferencesKey("lyricsRomanizeCyrillicByLine")
val TranslateLyricsKey = booleanPreferencesKey("translateLyrics")
val OpenRouterApiKey = stringPreferencesKey("openRouterApiKey")
val AiProviderKey = stringPreferencesKey("aiProvider")
val OpenRouterBaseUrlKey = stringPreferencesKey("openRouterBaseUrl")
val OpenRouterModelKey = stringPreferencesKey("openRouterModel")
val TranslateModeKey = stringPreferencesKey("translateMode")
val TranslateLanguageKey = stringPreferencesKey("translateLanguage")
val AutoTranslateKey = booleanPreferencesKey("autoTranslate")
val AiRecommendationsKey = booleanPreferencesKey("aiRecommendations")
val LastAiRecommendationUpdateDayKey = longPreferencesKey("lastAiRecommendationUpdateDay")
val CreateFromTasteDailyKey = booleanPreferencesKey("createFromTasteDaily")
val LastCreateFromTasteUpdateDayKey = longPreferencesKey("lastCreateFromTasteUpdateDay")
val DeeplApiKey = stringPreferencesKey("deeplApiKey")
val DeeplFormalityKey = stringPreferencesKey("deeplFormality")
val LyricsGlowEffectKey = booleanPreferencesKey("lyricsGlowEffect")
val AppleMusicLyricsBlurKey = booleanPreferencesKey("appleMusicLyricsBlur")
val LyricsStandardBlurKey = booleanPreferencesKey("lyricsStandardBlur")
val HideStatusBarOnFullscreenKey = booleanPreferencesKey("hideStatusBarOnFullscreen")

val LyricsAnimationStyleKey = stringPreferencesKey("lyricsAnimationStyle")

enum class LyricsAnimationStyle {
  NONE,
  FADE,
  GLOW,
  SLIDE,
  KARAOKE,
  APPLE,
  APPLE_V2,
  echomusic_1,
  LYRICS_V2,
  METRO_LYRICS,
}

val LyricsTextSizeKey = floatPreferencesKey("lyricsTextSize")
val LyricsLineSpacingKey = floatPreferencesKey("lyricsLineSpacing")

val PlayerVolumeKey = floatPreferencesKey("playerVolume")
val RepeatModeKey = intPreferencesKey("repeatMode")

val SearchSourceKey = stringPreferencesKey("searchSource")
val SwipeThumbnailKey = booleanPreferencesKey("swipeThumbnail")
val RotatingThumbnailKey = booleanPreferencesKey("rotatingThumbnail")
val CanvasThumbnailAnimationKey = booleanPreferencesKey("canvasThumbnailAnimation")
val CanvasSourcePriorityKey = stringPreferencesKey("canvasSourcePriority")
val SwipeSensitivityKey = floatPreferencesKey("swipeSensitivity")

enum class CanvasSourcePriority {
  APPLE_MUSIC,
  SPOTIFY,
}

enum class SearchSource {
  LOCAL,
  ONLINE;

  fun toggle() =
    when (this) {
      LOCAL -> ONLINE
      ONLINE -> LOCAL
    }
}

val VisitorDataKey = stringPreferencesKey("visitorData")
val DataSyncIdKey = stringPreferencesKey("dataSyncId")
val InnerTubeCookieKey = stringPreferencesKey("innerTubeCookie")
val InnerTubeAuthUserKey = stringPreferencesKey("innerTubeAuthUser")
val AccountNameKey = stringPreferencesKey("accountName")
val AccountEmailKey = stringPreferencesKey("accountEmail")
val AccountChannelHandleKey = stringPreferencesKey("accountChannelHandle")
val UseLoginForBrowse = booleanPreferencesKey("useLoginForBrowse")
val LastOpenedVersionCodeKey = intPreferencesKey("lastOpenedVersionCode")

val LanguageCodeToName =
  mapOf(
    "af" to "Afrikaans",
    "az" to "Azərbaycan",
    "id" to "Bahasa Indonesia",
    "ms" to "Bahasa Malaysia",
    "ca" to "Català",
    "cs" to "Čeština",
    "da" to "Dansk",
    "de" to "Deutsch",
    "et" to "Eesti",
    "en-GB" to "English (UK)",
    "en" to "English (US)",
    "es" to "Español (España)",
    "es-419" to "Español (Latinoamérica)",
    "eu" to "Euskara",
    "fil" to "Filipino",
    "fr" to "Français",
    "fr-CA" to "Français (Canada)",
    "gl" to "Galego",
    "hr" to "Hrvatski",
    "zu" to "IsiZulu",
    "is" to "Íslenska",
    "it" to "Italiano",
    "sw" to "Kiswahili",
    "lt" to "Lietuvių",
    "hu" to "Magyar",
    "nl" to "Nederlands",
    "no" to "Norsk",
    "or" to "Odia",
    "uz" to "O‘zbe",
    "pl" to "Polski",
    "pt-PT" to "Português",
    "pt" to "Português (Brasil)",
    "ro" to "Română",
    "sq" to "Shqip",
    "sk" to "Slovenčina",
    "sl" to "Slovenščina",
    "fi" to "Suomi",
    "sv" to "Svenska",
    "bo" to "Tibetan བོད་སྐད།",
    "vi" to "Tiếng Việt",
    "tr" to "Türkçe",
    "bg" to "Български",
    "ky" to "Кыргызча",
    "kk" to "Қазақ Тілі",
    "mk" to "Македонски",
    "mn" to "Монгол",
    "ru" to "Русский",
    "sr" to "Српски",
    "uk" to "Українська",
    "el" to "Ελληνικά",
    "hy" to "Հայերեն",
    "iw" to "עברית",
    "ur" to "اردو",
    "ar" to "العربية",
    "fa" to "فارسی",
    "ne" to "नेपाली",
    "mr" to "मराठी",
    "hi" to "हिन्दी",
    "bn" to "বাংলা",
    "pa" to "ਪੰਜਾਬੀ",
    "gu" to "ગુજરાતી",
    "ta" to "தமிழ்",
    "te" to "తెలుగు",
    "kn" to "ಕನ್ನಡ",
    "ml" to "മലയാളം",
    "si" to "සිංහල",
    "th" to "ภาษาไทย",
    "lo" to "ລາວ",
    "my" to "ဗမာ",
    "ka" to "ქართული",
    "am" to "አማርኛ",
    "km" to "ខ្មែរ",
    "zh-CN" to "中文 (简体)",
    "zh-TW" to "中文 (繁體)",
    "zh-HK" to "中文 (香港)",
    "ja" to "日本語",
    "ko" to "한국어",
  )

val CountryCodeToName =
  mapOf(
    "DZ" to "Algeria",
    "AR" to "Argentina",
    "AU" to "Australia",
    "AT" to "Austria",
    "AZ" to "Azerbaijan",
    "BH" to "Bahrain",
    "BD" to "Bangladesh",
    "BY" to "Belarus",
    "BE" to "Belgium",
    "BO" to "Bolivia",
    "BA" to "Bosnia and Herzegovina",
    "BR" to "Brazil",
    "BG" to "Bulgaria",
    "KH" to "Cambodia",
    "CA" to "Canada",
    "CL" to "Chile",
    "HK" to "Hong Kong",
    "CO" to "Colombia",
    "CR" to "Costa Rica",
    "HR" to "Croatia",
    "CY" to "Cyprus",
    "CZ" to "Czech Republic",
    "DK" to "Denmark",
    "DO" to "Dominican Republic",
    "EC" to "Ecuador",
    "EG" to "Egypt",
    "SV" to "El Salvador",
    "EE" to "Estonia",
    "FI" to "Finland",
    "FR" to "France",
    "GE" to "Georgia",
    "DE" to "Germany",
    "GH" to "Ghana",
    "GR" to "Greece",
    "GT" to "Guatemala",
    "HN" to "Honduras",
    "HU" to "Hungary",
    "IS" to "Iceland",
    "IN" to "India",
    "ID" to "Indonesia",
    "IQ" to "Iraq",
    "IE" to "Ireland",
    "IL" to "Israel",
    "IT" to "Italy",
    "JM" to "Jamaica",
    "JP" to "Japan",
    "JO" to "Jordan",
    "KZ" to "Kazakhstan",
    "KE" to "Kenya",
    "KR" to "South Korea",
    "KW" to "Kuwait",
    "LA" to "Lao",
    "LV" to "Latvia",
    "LB" to "Lebanon",
    "LY" to "Libya",
    "LI" to "Liechtenstein",
    "LT" to "Lithuania",
    "LU" to "Luxembourg",
    "MK" to "Macedonia",
    "MY" to "Malaysia",
    "MT" to "Malta",
    "MX" to "Mexico",
    "ME" to "Montenegro",
    "MA" to "Morocco",
    "NP" to "Nepal",
    "NL" to "Netherlands",
    "NZ" to "New Zealand",
    "NI" to "Nicaragua",
    "NG" to "Nigeria",
    "NO" to "Norway",
    "OM" to "Oman",
    "PK" to "Pakistan",
    "PA" to "Panama",
    "PG" to "Papua New Guinea",
    "PY" to "Paraguay",
    "PE" to "Peru",
    "PH" to "Philippines",
    "PL" to "Poland",
    "PT" to "Portugal",
    "PR" to "Puerto Rico",
    "QA" to "Qatar",
    "RO" to "Romania",
    "RU" to "Russian Federation",
    "SA" to "Saudi Arabia",
    "SN" to "Senegal",
    "RS" to "Serbia",
    "SG" to "Singapore",
    "SK" to "Slovakia",
    "SI" to "Slovenia",
    "ZA" to "South Africa",
    "ES" to "Spain",
    "LK" to "Sri Lanka",
    "SE" to "Sweden",
    "CH" to "Switzerland",
    "TW" to "Taiwan",
    "TZ" to "Tanzania",
    "TH" to "Thailand",
    "TN" to "Tunisia",
    "TR" to "Turkey",
    "UG" to "Uganda",
    "UA" to "Ukraine",
    "AE" to "United Arab Emirates",
    "GB" to "United Kingdom",
    "US" to "United States",
    "UY" to "Uruguay",
    "VE" to "Venezuela (Bolivarian Republic)",
    "VN" to "Vietnam",
    "YE" to "Yemen",
    "ZW" to "Zimbabwe",
  )

val SpatialAudioEnabledKey = booleanPreferencesKey("spatial_audio_enabled")
val SpatialAudioStrengthKey = floatPreferencesKey("spatial_audio_strength")
val CrossfeedEnabledKey = booleanPreferencesKey("crossfeed_enabled")
val BassBoostKey = floatPreferencesKey("bass_boost")
val VirtualizerKey = floatPreferencesKey("virtualizer")
val ListenBrainzEnabledKey = booleanPreferencesKey("listenbrainz_enabled")
val ListenBrainzTokenKey = stringPreferencesKey("listenbrainz_token")
val LrcLibLyricsEnabledKey = booleanPreferencesKey("lrclib_lyrics_enabled")
val KuGouLyricsEnabledKey = booleanPreferencesKey("kugou_lyrics_enabled")
val UnisonLyricsEnabledKey = booleanPreferencesKey("unison_lyrics_enabled")
val YouTubeSubtitleLyricsEnabledKey = booleanPreferencesKey("youtube_subtitle_lyrics_enabled")
val EnableCronetKey = booleanPreferencesKey("enable_cronet_http3")
val ForceOpusKey = booleanPreferencesKey("force_opus_audio")
val PreloadNextSongEnabledKey = booleanPreferencesKey("preload_next_song_enabled")
val PreloadNextSongLimitKey = intPreferencesKey("preload_next_song_limit")
val PreloadLyricsEnabledKey = booleanPreferencesKey("preload_lyrics_enabled")

val LiquidGlassGlobalEnabledKey = booleanPreferencesKey("liquidGlassGlobalEnabled")
val LiquidGlassTextColorKey = intPreferencesKey("liquidGlassTextColor")
val LiquidGlassSurfaceTintColorKey = intPreferencesKey("liquidGlassSurfaceTintColor")
val LiquidGlassSurfaceOpacityKey = floatPreferencesKey("liquidGlassSurfaceOpacity")
val LiquidGlassVibrancyKey = floatPreferencesKey("liquidGlassVibrancy")
val LiquidGlassBlurRadiusKey = floatPreferencesKey("liquidGlassBlurRadius")
val LiquidGlassLensHeightKey = floatPreferencesKey("liquidGlassLensHeight")
val LiquidGlassLensAmountKey = floatPreferencesKey("liquidGlassLensAmount")
val LiquidGlassChromaticAberrationKey = booleanPreferencesKey("liquidGlassChromaticAberration")
val LiquidGlassDepthEffectKey = booleanPreferencesKey("liquidGlassDepthEffect")
val LiquidGlassPlayerEnabledKey = booleanPreferencesKey("liquidGlassPlayerEnabled")
val LiquidGlassMiniPlayerEnabledKey = booleanPreferencesKey("liquidGlassMiniPlayerEnabled")
val LiquidGlassNavBarEnabledKey = booleanPreferencesKey("liquidGlassNavBarEnabled")
val LiquidGlassCardsEnabledKey = booleanPreferencesKey("liquidGlassCardsEnabled")
val LiquidGlassControlsEnabledKey = booleanPreferencesKey("liquidGlassControlsEnabled")

val UseFloatingNavBarKey = booleanPreferencesKey("useFloatingNavBar")
val SavedAccountsKey = stringPreferencesKey("savedAccounts")
val LiveBlurDensityKey = floatPreferencesKey("live_blur_density")

// Ambient Mode
val AmbientArtScaleKey = floatPreferencesKey("ambient_art_scale")
val AmbientShowTitleKey = booleanPreferencesKey("ambient_show_title")
val AmbientShowArtistKey = booleanPreferencesKey("ambient_show_artist")
val AmbientShowLyricsKey = booleanPreferencesKey("ambient_show_lyrics")
val AmbientShowArtKey = booleanPreferencesKey("ambient_show_art")
val AmbientFullScreenArtKey = booleanPreferencesKey("ambient_full_screen_art")

val AmbientSpacingKey = floatPreferencesKey("ambient_spacing")

enum class AppFont(val value: String) {
  SYSTEM("system"),
  GOOGLE_SANS("google_sans"),
  SANS_FLEX("sans_flex"),
  OUTFIT("outfit"),
  PLUS_JAKARTA_SANS("plus_jakarta_sans"),
  CUSTOM("custom");

  companion object {
    fun fromValue(value: String): AppFont = entries.find { it.value == value } ?: SYSTEM
  }
}

val SelectedFontKey = stringPreferencesKey("selected_app_font")
val CustomFontPathKey = stringPreferencesKey("custom_font_path")
val BlockedArtistsKey = stringSetPreferencesKey("blockedArtists")

val EnableBitPerfectUsbDacKey = booleanPreferencesKey("enable_bit_perfect_usb_dac")
val UsbDacVolumeModeKey = stringPreferencesKey("usb_dac_volume_mode")

enum class RecommendationSource {
  YOUTUBE,
  SPOTIFY,
}

val RecommendationSourceKey = stringPreferencesKey("recommendation_source")

// Dynamic Island System Overlay
enum class DynamicIslandVisualizerStyle {
  BARS,
  LIQUID_WAVE,
  DROPLETS,
  RIPPLE;

  companion object {
    fun fromString(value: String?): DynamicIslandVisualizerStyle =
      entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: BARS
  }
}

val DynamicIslandEnabledKey = booleanPreferencesKey("dynamic_island_enabled")
val DynamicIslandLiquidGlassKey = booleanPreferencesKey("dynamic_island_liquid_glass")
val DynamicIslandOnlyOutsideAppKey = booleanPreferencesKey("dynamic_island_only_outside_app")
val DynamicIslandOffsetXKey = intPreferencesKey("dynamic_island_offset_x")
val DynamicIslandOffsetYKey = intPreferencesKey("dynamic_island_offset_y")
val DynamicIslandScaleKey = floatPreferencesKey("dynamic_island_scale")
val DynamicIslandVisualizerStyleKey = stringPreferencesKey("dynamic_island_visualizer_style")
val GreetingNameKey = stringPreferencesKey("greeting_name")

enum class MiniPlayerStyle {
  NORMAL,
  CAPSULE,
}

val MiniPlayerStyleKey = stringPreferencesKey("miniPlayerStyle")

// Desk Buddy (Pixel Cat)
val DeskBuddyVisibleKey = booleanPreferencesKey("desk_buddy_visible")
val DeskBuddyCatNameKey = stringPreferencesKey("desk_buddy_cat_name")
val DeskBuddyFurKey = stringPreferencesKey("desk_buddy_fur")
val DeskBuddyModelStyleKey = stringPreferencesKey("desk_buddy_model_style")
val DeskBuddyRoamModeKey = stringPreferencesKey("desk_buddy_roam_mode")
val DeskBuddySizeKey = stringPreferencesKey("desk_buddy_size")
val DeskBuddyHouseCornerKey = stringPreferencesKey("desk_buddy_house_corner")
val DeskBuddyHouseStyleKey = stringPreferencesKey("desk_buddy_house_style")
val DeskBuddyParkedKey = booleanPreferencesKey("desk_buddy_parked")
val DeskBuddyEquippedAccessoryKey = stringPreferencesKey("desk_buddy_equipped_accessory")
val DeskBuddyHeadAccessoryKey = stringPreferencesKey("desk_buddy_head_accessory")
val DeskBuddyEyeAccessoryKey = stringPreferencesKey("desk_buddy_eye_accessory")
val DeskBuddyNeckAccessoryKey = stringPreferencesKey("desk_buddy_neck_accessory")
val DeskBuddySideAccessoryKey = stringPreferencesKey("desk_buddy_side_accessory")
val DeskBuddyBrowseXKey = floatPreferencesKey("desk_buddy_browse_x")
val DeskBuddyBrowseYKey = floatPreferencesKey("desk_buddy_browse_y")
val DeskBuddyPlayerXKey = floatPreferencesKey("desk_buddy_player_x")
val DeskBuddyPlayerYKey = floatPreferencesKey("desk_buddy_player_y")
val DeskBuddyMiniPlayerXKey = floatPreferencesKey("desk_buddy_mini_player_x")
val DeskBuddyXpKey = intPreferencesKey("desk_buddy_xp")
val DeskBuddyListenMinutesKey = intPreferencesKey("desk_buddy_listen_minutes")
val DeskBuddyLikesCountKey = intPreferencesKey("desk_buddy_likes_count")
val DeskBuddyStreakDaysKey = intPreferencesKey("desk_buddy_streak_days")
val DeskBuddyLastActiveDayKey = longPreferencesKey("desk_buddy_last_active_day")
val DeskBuddyLastPetAtKey = longPreferencesKey("desk_buddy_last_pet_at")
val DeskBuddyLastLikeAtKey = longPreferencesKey("desk_buddy_last_like_at")
val DeskBuddyXpDayEpochKey = longPreferencesKey("desk_buddy_xp_day_epoch")
val DeskBuddyDailyListenXpKey = intPreferencesKey("desk_buddy_daily_listen_xp")
val DeskBuddyDailyLikeXpKey = intPreferencesKey("desk_buddy_daily_like_xp")
val DeskBuddyDailyPetXpKey = intPreferencesKey("desk_buddy_daily_pet_xp")
val DeskBuddyHouseHealthKey = stringPreferencesKey("desk_buddy_house_health")
val DeskBuddyHighestEarnedHouseKey = intPreferencesKey("desk_buddy_highest_earned_house")
val DeskBuddyActiveHouseCapKey = intPreferencesKey("desk_buddy_active_house_cap")
val DeskBuddyPreRuinStreakKey = intPreferencesKey("desk_buddy_pre_ruin_streak")
val DeskBuddyPreRuinStyleKey = intPreferencesKey("desk_buddy_pre_ruin_style")
val DeskBuddyRuinedSinceDayKey = longPreferencesKey("desk_buddy_ruined_since_day")
val DeskBuddyRenovationMinKey = intPreferencesKey("desk_buddy_renovation_min")
val DeskBuddyRenovationDaysKey = intPreferencesKey("desk_buddy_renovation_days")
val DeskBuddyLastRenovationDayKey = longPreferencesKey("desk_buddy_last_renovation_day")
val DeskBuddyRenovationTodayMinKey = intPreferencesKey("desk_buddy_renovation_today_min")
val DeskBuddyRebuildStreakKey = intPreferencesKey("desk_buddy_rebuild_streak")
val DeskBuddyRebuildMinKey = intPreferencesKey("desk_buddy_rebuild_min")
val DeskBuddyLastRebuildDayKey = longPreferencesKey("desk_buddy_last_rebuild_day")
val DeskBuddyRebuildTodayMinKey = intPreferencesKey("desk_buddy_rebuild_today_min")
val DeskBuddyRestoreRemainingKey = intPreferencesKey("desk_buddy_restore_remaining")
val DeskBuddyRestoreEarnedKey = intPreferencesKey("desk_buddy_restore_earned")
val DeskBuddyRestoreMinPoolKey = intPreferencesKey("desk_buddy_restore_min_pool")
val DeskBuddyMonthlyConsecDaysKey = intPreferencesKey("desk_buddy_monthly_consec_days")
val DeskBuddyLastMonthlyDayKey = longPreferencesKey("desk_buddy_last_monthly_day")
val DeskBuddyRestoreMonthKey = intPreferencesKey("desk_buddy_restore_month_key")
val DeskBuddyPendingPlaySecondsKey = intPreferencesKey("desk_buddy_pending_play_seconds")

// Lyric Video Studio Preferences
val LyricVideoCardStyleKey = stringPreferencesKey("lyric_video_card_style")
val LyricVideoAspectRatioKey = stringPreferencesKey("lyric_video_aspect_ratio")
val LyricVideoExportPresetKey = stringPreferencesKey("lyric_video_export_preset")
val LyricVideoBackgroundStyleKey = stringPreferencesKey("lyric_video_background_style")
val LyricVideoFontKey = stringPreferencesKey("lyric_video_font")
val LyricVideoFontWeightKey = stringPreferencesKey("lyric_video_font_weight")
val LyricVideoTextAlignKey = stringPreferencesKey("lyric_video_text_align")
val LyricVideoTextScaleKey = stringPreferencesKey("lyric_video_text_scale")
val LyricVideoScrubberStyleKey = stringPreferencesKey("lyric_video_scrubber_style")
val LyricVideoShowWatermarkKey = booleanPreferencesKey("lyric_video_show_watermark")
