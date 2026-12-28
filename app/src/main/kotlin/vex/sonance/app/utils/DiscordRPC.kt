package vex.sonance.app.utils

import android.content.Context
import timber.log.Timber
import vex.sonance.app.BuildConfig
import vex.sonance.app.R
import vex.sonance.app.constants.DiscordActivityButton1CustomUrlKey
import vex.sonance.app.constants.DiscordActivityButton1EnabledKey
import vex.sonance.app.constants.DiscordActivityButton1LabelKey
import vex.sonance.app.constants.DiscordActivityButton1UrlSourceKey
import vex.sonance.app.constants.DiscordActivityButton2CustomUrlKey
import vex.sonance.app.constants.DiscordActivityButton2EnabledKey
import vex.sonance.app.constants.DiscordActivityButton2LabelKey
import vex.sonance.app.constants.DiscordActivityButton2UrlSourceKey
import vex.sonance.app.constants.DiscordActivityTypeKey
import vex.sonance.app.constants.DiscordLargeImageCustomUrlKey
import vex.sonance.app.constants.DiscordLargeImageTypeKey
import vex.sonance.app.constants.DiscordShowWhenPausedKey
import vex.sonance.app.constants.DiscordSmallImageCustomUrlKey
import vex.sonance.app.constants.DiscordSmallImageTypeKey
import vex.sonance.app.db.entities.Song
import vex.sonance.app.discord.DiscordActivityPlatform
import vex.sonance.app.discord.DiscordActivityType
import vex.sonance.app.discord.DiscordOnlineStatus
import vex.sonance.app.discord.DiscordPresenceActivity
import vex.sonance.app.discord.DiscordPresenceAssets
import vex.sonance.app.discord.DiscordPresenceButton
import vex.sonance.app.discord.DiscordPresenceTimestamps
import vex.sonance.app.discord.DiscordSocialPresenceClient
import vex.sonance.app.discord.DiscordStatusDisplayType

/** Publishes playback status, artwork, timestamps, and action buttons to Discord Rich Presence. */
class DiscordRPC(
  private val context: Context,
  private val accessToken: String,
) {
  companion object {
    const val SONANCE_WEB_URL = "https://sonance-web.vercel.app/"
    private const val PAUSE_IMAGE_URL = "https://sonance-web.vercel.app/assets/icon.png"
    private const val APP_ICON_URL = "https://sonance-web.vercel.app/assets/icon.png"
    private const val DISCORD_APP_NAME = "Sonance"
    private const val TAG = "DiscordRPC"
  }

  private var lastSongId: String? = null

  fun isRpcRunning(): Boolean = DiscordSocialPresenceClient.isStarted

  suspend fun stopActivity() {
    DiscordSocialPresenceClient.clearPresence(accessToken).getOrElse {
      Timber.tag(TAG).v(it, "clearPresence failed")
    }
  }

  suspend fun closeRPC() {
    DiscordSocialPresenceClient.close().getOrElse { Timber.tag(TAG).v(it, "close failed") }
  }

  suspend fun updateSong(
    song: Song,
    currentPlaybackTimeMillis: Long,
    isPaused: Boolean = false,
  ) = runCatching {
    if (lastSongId != song.song.id) {
      DiscordImageResolver.clearCache()
      lastSongId = song.song.id
    }

    val showWhenPaused = context.dataStore[DiscordShowWhenPausedKey] ?: true
    if (isPaused && !showWhenPaused) {
      Timber.tag(TAG).v("Paused and show-when-paused is disabled; clearing Discord presence")
      stopActivity()
      return@runCatching
    }

    val appName = DISCORD_APP_NAME
    val activityDetails =
      song.song.title.ifBlank { appName }.toDiscordText(maxLength = 128, fallback = appName)
    val activityState =
      song.artists
        .joinToString { it.name }
        .ifBlank { appName }
        .toDiscordText(maxLength = 128, fallback = appName)

    val baseSongUrl = song.youtubeMusicUrl()
    val resolvedImages = DiscordImageResolver.resolveImagesForSong(context, song)
    val largeImageType = context.dataStore[DiscordLargeImageTypeKey] ?: "thumbnail"
    val largeImageCustomUrl = context.dataStore[DiscordLargeImageCustomUrlKey] ?: ""
    val smallImageType = context.dataStore[DiscordSmallImageTypeKey] ?: "artist"
    val smallImageCustomUrl = context.dataStore[DiscordSmallImageCustomUrlKey] ?: ""

    val largeImage =
      resolveAssetImage(
        imageType = largeImageType,
        customUrl = largeImageCustomUrl,
        resolvedImages = resolvedImages,
        song = song,
      )
    val smallImage =
      if (isPaused) {
        PAUSE_IMAGE_URL
      } else {
        resolveAssetImage(
          imageType = smallImageType,
          customUrl = smallImageCustomUrl,
          resolvedImages = resolvedImages,
          song = song,
        )
      }

    val largeText = song.song.albumName ?: song.album?.title ?: song.song.title
    val smallText = if (isPaused) "Paused" else resolveSmallText(song, smallImageType, appName)

    val activity =
      DiscordPresenceActivity(
        applicationId = BuildConfig.DISCORD_APPLICATION_ID_LONG,
        name = appName.toDiscordText(maxLength = 128, fallback = appName),
        type =
          DiscordActivityType.fromPreference(
            context.dataStore[DiscordActivityTypeKey] ?: "LISTENING"
          ),
        details = activityDetails,
        state = activityState,
        detailsUrl = baseSongUrl.toDiscordUrl(),
        assets =
          DiscordPresenceAssets(
            largeImage = largeImage.toDiscordUrl(),
            largeText = largeText.toDiscordText(maxLength = 128),
            largeUrl = largeImage.toDiscordUrl(),
            smallImage = smallImage.toDiscordUrl(),
            smallText = smallText.toDiscordText(maxLength = 128),
            smallUrl = baseSongUrl.toDiscordUrl(),
          ),
        buttons = resolveButtons(song),
        timestamps = buildTimestamps(song, currentPlaybackTimeMillis, isPaused, showWhenPaused),
        statusDisplayType = DiscordStatusDisplayType.Name,
        supportedPlatforms = DiscordActivityPlatform.Android.bit,
        onlineStatus = DiscordOnlineStatus.Online,
      )

    DiscordSocialPresenceClient.updatePresence(accessToken = accessToken, activity = activity)
      .getOrThrow()

    Timber.tag(TAG)
      .i(
        "Updated Discord presence via Gateway name=%s details=%s state=%s",
        appName,
        activityDetails,
        activityState,
      )
  }

  suspend fun refreshActivity(
    song: Song,
    currentPlaybackTimeMillis: Long,
    isPaused: Boolean = false,
  ) = runCatching { updateSong(song, currentPlaybackTimeMillis, isPaused).getOrThrow() }

  private fun resolveAssetImage(
    imageType: String,
    customUrl: String,
    resolvedImages: ResolvedDiscordImages,
    song: Song,
  ): String? =
    if (imageType.equals("appicon", ignoreCase = true)) {
      APP_ICON_URL
    } else {
      DiscordImageResolver.buildImageUrl(
        imageType = imageType,
        customUrl = customUrl,
        resolvedImages = resolvedImages,
        song = song,
      )
    }

  private fun resolveSmallText(
    song: Song,
    smallImageType: String,
    appName: String,
  ): String? {
    val base =
      when (smallImageType.lowercase()) {
        "song" -> song.song.title
        "artist" -> song.artists.firstOrNull()?.name
        "thumbnail",
        "album" -> song.song.albumName ?: song.album?.title
        "appicon",
        "app" -> appName
        "dontshow",
        "none" -> null
        else -> song.artists.firstOrNull()?.name
      }
    return base?.let { "$it on $appName" }
  }

  private suspend fun resolveButtons(song: Song): List<DiscordPresenceButton> {
    val button1Label =
      context.dataStore[DiscordActivityButton1LabelKey] ?: "Listen on YouTube Music"
    val button1Enabled = context.dataStore[DiscordActivityButton1EnabledKey] ?: true
    val rawButton2Label = context.dataStore[DiscordActivityButton2LabelKey] ?: "Go to Sonance"
    val button2Label =
      if (rawButton2Label == "Go to Echo Music") "Go to Sonance" else rawButton2Label
    val button2Enabled = context.dataStore[DiscordActivityButton2EnabledKey] ?: true
    val button1UrlSource = context.dataStore[DiscordActivityButton1UrlSourceKey] ?: "songurl"
    val button1CustomUrl = context.dataStore[DiscordActivityButton1CustomUrlKey] ?: ""
    val button2UrlSource = context.dataStore[DiscordActivityButton2UrlSourceKey] ?: "custom"
    val rawButton2Url = context.dataStore[DiscordActivityButton2CustomUrlKey].orEmpty().trim()
    val button2CustomUrl =
      if (
        rawButton2Url.isBlank() ||
          rawButton2Url.equals("https://github.com/Vexxxz/Sonance", ignoreCase = true) ||
          rawButton2Url.contains("EchoMusicApp", ignoreCase = true) ||
          rawButton2Url.contains("echomusic.fun", ignoreCase = true)
      ) {
        SONANCE_WEB_URL
      } else {
        rawButton2Url
      }

    return buildList {
        if (button1Enabled) {
          resolveUrl(button1UrlSource, song, button1CustomUrl)
            ?.takeIf { button1Label.isNotBlank() && it.isNotBlank() }
            ?.let { add(DiscordPresenceButton(button1Label.toButtonLabel(), it)) }
        }
        if (button2Enabled) {
          resolveUrl(button2UrlSource, song, button2CustomUrl)
            ?.takeIf { button2Label.isNotBlank() && it.isNotBlank() }
            ?.let { add(DiscordPresenceButton(button2Label.toButtonLabel(), it)) }
        }
      }
      .take(2)
  }

  private fun resolveUrl(
    source: String,
    song: Song,
    custom: String,
  ): String? =
    when (source.lowercase()) {
      "songurl" -> song.youtubeMusicUrl()
      "artisturl" ->
        song.artists
          .firstOrNull()
          ?.id
          ?.takeUnless {
            song.song.isLocal || it.startsWith("LOCAL_ARTIST_") || it.isLocalMediaId()
          }
          ?.let { "https://music.youtube.com/channel/$it" }
      "albumurl" -> song.album?.playlistId?.let { "https://music.youtube.com/playlist?list=$it" }
      "custom" -> custom.normalizeUrl()
      else -> null
    }?.toDiscordUrl()

  private fun buildTimestamps(
    song: Song,
    currentPlaybackTimeMillis: Long,
    isPaused: Boolean,
    showWhenPaused: Boolean,
  ): DiscordPresenceTimestamps {
    if (isPaused && showWhenPaused) {
      val pausedStartMs = System.currentTimeMillis() - currentPlaybackTimeMillis.coerceAtLeast(0L)
      return DiscordPresenceTimestamps(startMs = pausedStartMs)
    }

    val durationSeconds = song.song.duration.toLong()
    if (isPaused || durationSeconds <= 0L) return DiscordPresenceTimestamps()

    val startMs = System.currentTimeMillis() - currentPlaybackTimeMillis.coerceAtLeast(0L)
    return DiscordPresenceTimestamps(startMs = startMs, endMs = startMs + durationSeconds * 1000L)
  }

  private fun String.normalizeUrl(): String? {
    val trimmed = trim()
    if (trimmed.isBlank()) return null
    return if (
      trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
    ) {
      trimmed
    } else {
      "https://$trimmed"
    }
  }

  private fun String?.toDiscordText(maxLength: Int, fallback: String? = null): String? {
    val value = this?.trim().orEmpty().ifBlank { fallback?.trim().orEmpty() }
    return value.takeIf { it.length >= 2 }?.take(maxLength)
  }

  private fun String?.toDiscordUrl(): String? = this?.normalizeUrl()?.take(256)

  private fun String.toButtonLabel(): String =
    trim().take(32).ifBlank { context.getString(R.string.app_name) }

  private fun Song.youtubeMusicUrl(): String? =
    song.id
      .takeUnless { song.isLocal || it.isLocalMediaId() }
      ?.let { "https://music.youtube.com/watch?v=$it" }
}
