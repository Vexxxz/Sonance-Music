package vex.sonance.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.media3.common.Player
import vex.sonance.app.R
import vex.sonance.app.buddy.CatMood

/**
 * Constructs [RemoteViews] hierarchies for every Sonance home-screen widget variant while sharing
 * progress, metadata, and transport-control wiring.
 */
internal class SonanceWidgetViewBuilders(
  private val context: Context,
  private val artwork: WidgetArtworkRenderer,
  private val intents: WidgetIntentFactory,
) {

  fun createClassicForSize(
    options: Bundle,
    title: String,
    artist: String,
    albumArt: Bitmap?,
    isPlaying: Boolean,
    isLiked: Boolean,
    duration: Long,
    currentPosition: Long,
  ): RemoteViews {
    val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
    val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)

    return when {
      minWidth < 180 && minHeight < 100 -> createCompactSquare(albumArt, isPlaying)
      minWidth >= 180 && minHeight < 100 ->
        createCompactWide(title, artist, albumArt, isPlaying, isLiked, duration, currentPosition)
      else ->
        createClassicFull(title, artist, albumArt, isPlaying, isLiked, duration, currentPosition)
    }
  }

  private fun createClassicFull(
    title: String,
    artist: String,
    albumArt: Bitmap?,
    isPlaying: Boolean,
    isLiked: Boolean,
    duration: Long,
    currentPosition: Long,
  ): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_music_player)
    views.setTextViewText(R.id.widget_song_title, title)
    views.setTextViewText(R.id.widget_artist_name, artist)
    views.setImageViewBitmap(
      R.id.widget_album_art,
      albumArt?.let { artwork.getRoundedCornerBitmap(it, 48f) }
        ?: artwork.getRoundedDefaultIcon(48f),
    )
    views.setImageViewResource(
      R.id.widget_play_pause,
      if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
    )
    views.setImageViewResource(
      R.id.widget_like_button,
      if (isLiked) R.drawable.ic_widget_heart_nav else R.drawable.ic_widget_heart_outline_nav,
    )
    bindProgressLevel(views, R.id.widget_progress_fill, duration, currentPosition)
    views.setOnClickPendingIntent(R.id.widget_album_art, intents.nowPlaying())
    views.setOnClickPendingIntent(R.id.widget_play_pause_container, intents.playPause())
    views.setOnClickPendingIntent(R.id.widget_like_button, intents.like())
    return views
  }

  private fun createCompactSquare(albumArt: Bitmap?, isPlaying: Boolean): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_compact_square)
    views.setImageViewBitmap(
      R.id.widget_compact_album_art,
      albumArt?.let { artwork.getRoundedCornerBitmap(it, 48f) }
        ?: artwork.getRoundedDefaultIcon(48f),
    )
    views.setImageViewResource(
      R.id.widget_compact_play_pause,
      if (isPlaying) R.drawable.ic_widget_pause_low else R.drawable.ic_widget_play_low,
    )
    views.setOnClickPendingIntent(R.id.widget_compact_album_art, intents.nowPlaying())
    views.setOnClickPendingIntent(R.id.widget_compact_play_container, intents.playPause())
    return views
  }

  private fun createCompactWide(
    title: String,
    artist: String,
    albumArt: Bitmap?,
    isPlaying: Boolean,
    isLiked: Boolean,
    duration: Long,
    currentPosition: Long,
  ): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_compact_wide)
    views.setTextViewText(R.id.widget_wide_song_title, title)
    views.setTextViewText(R.id.widget_wide_artist_name, artist)
    views.setImageViewBitmap(
      R.id.widget_wide_album_art,
      albumArt?.let { artwork.getRoundedCornerBitmap(it, 48f) }
        ?: artwork.getRoundedDefaultIcon(48f),
    )
    views.setImageViewResource(
      R.id.widget_wide_play_pause,
      if (isPlaying) R.drawable.ic_widget_pause_low else R.drawable.ic_widget_play_low,
    )
    views.setImageViewResource(
      R.id.widget_wide_like_button,
      if (isLiked) R.drawable.ic_widget_heart_nav else R.drawable.ic_widget_heart_outline_nav,
    )
    bindProgressLevel(views, R.id.widget_wide_progress_fill, duration, currentPosition)
    views.setOnClickPendingIntent(R.id.widget_wide_album_art, intents.nowPlaying())
    views.setOnClickPendingIntent(R.id.widget_wide_play_container, intents.playPause())
    views.setOnClickPendingIntent(R.id.widget_wide_like_button, intents.like())
    return views
  }

  fun createTurntable(circularAlbumArt: Bitmap?, isPlaying: Boolean): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_turntable)
    views.setImageViewBitmap(
      R.id.widget_turntable_album_art,
      circularAlbumArt ?: artwork.getCircularDefaultIcon(),
    )
    views.setImageViewResource(
      R.id.widget_turntable_play_pause,
      if (isPlaying) R.drawable.ic_widget_pause_secondary else R.drawable.ic_widget_play_secondary,
    )
    views.setOnClickPendingIntent(R.id.widget_turntable_album_art, intents.nowPlaying())
    views.setOnClickPendingIntent(
      R.id.widget_turntable_play_container,
      intents.turntablePlayPause(),
    )
    views.setOnClickPendingIntent(R.id.widget_turntable_prev_button, intents.turntablePrevious())
    views.setOnClickPendingIntent(R.id.widget_turntable_next_button, intents.turntableNext())
    return views
  }

  fun createModernFlow(
    title: String,
    artist: String,
    roundedAlbumArt: Bitmap?,
    isPlaying: Boolean,
    isLiked: Boolean,
    duration: Long,
    currentPosition: Long,
  ): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_modern_flow)
    bindTrackHeader(views, title, artist, roundedAlbumArt ?: artwork.getRoundedDefaultIcon(36f))
    bindBoldTransport(views, isPlaying)
    bindLikeIcon(views, isLiked)
    bindProgressWithTimestamps(views, duration, currentPosition)
    views.setOnClickPendingIntent(R.id.widget_cast_button, intents.outputSwitcher())
    views.setOnClickPendingIntent(R.id.widget_like_button, intents.like())
    views.setOnClickPendingIntent(R.id.widget_queue_button, intents.queue())
    return views
  }

  fun createCompactGlow(
    title: String,
    artist: String,
    roundedAlbumArt: Bitmap?,
    isPlaying: Boolean,
  ): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_compact_glow)
    bindTrackHeader(views, title, artist, roundedAlbumArt ?: artwork.getRoundedDefaultIcon(36f))
    bindBoldTransport(views, isPlaying)
    return views
  }

  fun createShowcaseCard(
    title: String,
    artist: String,
    bannerAlbumArt: Bitmap?,
    isPlaying: Boolean,
    isLiked: Boolean,
    duration: Long,
    currentPosition: Long,
  ): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_showcase_card)
    bindTrackHeader(views, title, artist, bannerAlbumArt ?: artwork.getRoundedDefaultIcon(44f))
    bindBoldTransport(views, isPlaying)
    bindLikeIcon(views, isLiked)
    views.setImageViewResource(R.id.widget_soundwave_logo, R.drawable.ic_sonance_mark)
    bindProgressWithTimestamps(views, duration, currentPosition)
    views.setOnClickPendingIntent(R.id.widget_soundwave_logo, intents.nowPlaying())
    views.setOnClickPendingIntent(R.id.widget_cast_button, intents.outputSwitcher())
    views.setOnClickPendingIntent(R.id.widget_like_button, intents.like())
    views.setOnClickPendingIntent(R.id.widget_options_button, intents.songOptions())
    return views
  }

  fun createSlimStrip(
    title: String,
    artist: String,
    roundedAlbumArt: Bitmap?,
    isPlaying: Boolean,
    duration: Long,
    currentPosition: Long,
  ): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_slim_strip)
    bindTrackHeader(views, title, artist, roundedAlbumArt ?: artwork.getRoundedDefaultIcon(32f))
    bindBoldTransport(views, isPlaying)
    bindProgressWithTimestamps(views, duration, currentPosition)
    views.setOnClickPendingIntent(R.id.widget_cast_button, intents.outputSwitcher())
    return views
  }

  fun createVinylSquare(
    title: String,
    artist: String,
    vinylDisc: Bitmap,
    isPlaying: Boolean,
    duration: Long,
    currentPosition: Long,
    vinylAngle: Float,
  ): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_vinyl_square)
    bindVinylCommon(
      views = views,
      title = title,
      artist = artist,
      vinylDisc = vinylDisc,
      playIconRes =
        if (isPlaying) R.drawable.ic_widget_pause_bold_white
        else R.drawable.ic_widget_play_bold_white,
      isPlaying = isPlaying,
      duration = duration,
      currentPosition = currentPosition,
      vinylAngle = vinylAngle,
    )
    views.setOnClickPendingIntent(R.id.widget_vinyl_container, intents.nowPlaying())
    return views
  }

  fun createVintageTurntable(
    title: String,
    artist: String,
    vintageVinylDisc: Bitmap,
    isPlaying: Boolean,
    duration: Long,
    currentPosition: Long,
    vinylAngle: Float,
  ): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_vintage_turntable)
    bindVinylCommon(
      views = views,
      title = title,
      artist = artist,
      vinylDisc = vintageVinylDisc,
      playIconRes =
        if (isPlaying) R.drawable.ic_widget_pause_brown else R.drawable.ic_widget_play_brown,
      isPlaying = isPlaying,
      duration = duration,
      currentPosition = currentPosition,
      vinylAngle = vinylAngle,
    )
    return views
  }

  fun createDeskBuddy(
    title: String,
    artist: String,
    vinylDisc: Bitmap,
    catBitmap: Bitmap,
    level: Int,
    mood: CatMood,
    isPlaying: Boolean,
    vinylAngle: Float,
    catName: String = "",
  ): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_desk_buddy)
    val moodLabel = resolveMoodLabel(mood)
    val resolvedName =
      catName.trim().ifEmpty { context.getString(R.string.desk_buddy_default_cat_name) }
    views.setImageViewBitmap(R.id.widget_buddy_cat, catBitmap)
    views.setTextViewText(
      R.id.widget_buddy_status,
      "$resolvedName \u00B7 Lv.$level \u00B7 $moodLabel",
    )
    views.setImageViewBitmap(R.id.widget_vinyl_disc, vinylDisc)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      views.setFloat(R.id.widget_vinyl_disc, "setRotation", vinylAngle)
    }
    views.setTextViewText(R.id.widget_song_title, title)
    views.setTextViewText(R.id.widget_artist_name, artist)
    views.setImageViewResource(
      R.id.widget_play_pause_icon,
      if (isPlaying) R.drawable.ic_widget_pause_bold_white
      else R.drawable.ic_widget_play_bold_white,
    )
    views.setOnClickPendingIntent(R.id.widget_play_pause_button, intents.playPause())
    views.setOnClickPendingIntent(R.id.widget_next_button, intents.next())
    views.setOnClickPendingIntent(android.R.id.background, intents.nowPlaying())
    views.setOnClickPendingIntent(R.id.widget_buddy_cat, intents.nowPlaying())
    views.setOnClickPendingIntent(R.id.widget_vinyl_disc, intents.nowPlaying())
    views.setOnClickPendingIntent(R.id.widget_song_title, intents.nowPlaying())
    views.setOnClickPendingIntent(R.id.widget_artist_name, intents.nowPlaying())
    return views
  }

  fun createAdaptiveCompact(
    title: String,
    artist: String,
    albumArt: Bitmap?,
    isPlaying: Boolean,
    isShuffle: Boolean,
    repeatMode: Int,
  ): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_adaptive_compact)
    bindAdaptiveBase(views, title, artist, albumArt, isPlaying, isShuffle, repeatMode)
    views.setOnClickPendingIntent(R.id.widget_adaptive_root, intents.nowPlaying())
    return views
  }

  fun createAdaptiveExpanded(
    widgetId: Int,
    title: String,
    artist: String,
    albumArt: Bitmap?,
    isPlaying: Boolean,
    isShuffle: Boolean,
    repeatMode: Int,
  ): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_adaptive_expanded)
    bindAdaptiveBase(views, title, artist, albumArt, isPlaying, isShuffle, repeatMode)

    val serviceIntent =
      Intent(context, AdaptiveQueueWidgetService::class.java).apply {
        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        data = Uri.parse("widget://adaptive/queue/$widgetId")
      }
    views.setRemoteAdapter(R.id.widget_queue_list, serviceIntent)
    views.setEmptyView(R.id.widget_queue_list, R.id.widget_queue_empty)

    val clickIntent =
      Intent(context, MusicWidgetReceiver::class.java).apply {
        action = MusicWidgetReceiver.ACTION_SKIP_TO_QUEUE_ITEM
      }
    val flags =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
      } else {
        PendingIntent.FLAG_UPDATE_CURRENT
      }
    views.setPendingIntentTemplate(
      R.id.widget_queue_list,
      PendingIntent.getBroadcast(context, 920, clickIntent, flags),
    )
    return views
  }

  private fun bindTrackHeader(views: RemoteViews, title: String, artist: String, art: Bitmap) {
    views.setTextViewText(R.id.widget_song_title, title)
    views.setTextViewText(R.id.widget_artist_name, artist)
    views.setImageViewBitmap(R.id.widget_album_art, art)
    views.setOnClickPendingIntent(R.id.widget_album_art, intents.nowPlaying())
    views.setOnClickPendingIntent(R.id.widget_song_title, intents.nowPlaying())
    views.setOnClickPendingIntent(R.id.widget_artist_name, intents.nowPlaying())
  }

  private fun bindBoldTransport(views: RemoteViews, isPlaying: Boolean) {
    val playIcon =
      if (isPlaying) R.drawable.ic_widget_pause_bold_white else R.drawable.ic_widget_play_bold_white
    views.setImageViewResource(R.id.widget_play_pause, playIcon)
    views.setOnClickPendingIntent(R.id.widget_prev_button, intents.previous())
    views.setOnClickPendingIntent(R.id.widget_play_pause_container, intents.playPause())
    views.setOnClickPendingIntent(R.id.widget_next_button, intents.next())
  }

  private fun bindLikeIcon(views: RemoteViews, isLiked: Boolean) {
    views.setImageViewResource(
      R.id.widget_like_icon,
      if (isLiked) R.drawable.ic_widget_heart_filled_clean else R.drawable.ic_widget_heart_clean,
    )
  }

  private fun bindVinylCommon(
    views: RemoteViews,
    title: String,
    artist: String,
    vinylDisc: Bitmap,
    playIconRes: Int,
    isPlaying: Boolean,
    duration: Long,
    currentPosition: Long,
    vinylAngle: Float,
  ) {
    views.setTextViewText(R.id.widget_song_title, title)
    views.setTextViewText(R.id.widget_artist_name, artist)
    views.setImageViewBitmap(R.id.widget_vinyl_disc, vinylDisc)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      views.setFloat(R.id.widget_vinyl_disc, "setRotation", vinylAngle)
      views.setFloat(R.id.widget_tonearm, "setRotation", if (isPlaying) 0f else -18f)
    }
    views.setImageViewResource(R.id.widget_play_pause, playIconRes)
    bindProgressWithTimestamps(views, duration, currentPosition)
    views.setOnClickPendingIntent(R.id.widget_vinyl_disc, intents.nowPlaying())
    views.setOnClickPendingIntent(R.id.widget_song_title, intents.nowPlaying())
    views.setOnClickPendingIntent(R.id.widget_artist_name, intents.nowPlaying())
    views.setOnClickPendingIntent(R.id.widget_prev_button, intents.previous())
    views.setOnClickPendingIntent(R.id.widget_play_pause_container, intents.playPause())
    views.setOnClickPendingIntent(R.id.widget_next_button, intents.next())
  }

  private fun bindAdaptiveBase(
    views: RemoteViews,
    title: String,
    artist: String,
    albumArt: Bitmap?,
    isPlaying: Boolean,
    isShuffle: Boolean,
    repeatMode: Int,
  ) {
    views.setTextViewText(R.id.widget_song_title, title)
    views.setTextViewText(R.id.widget_artist_name, artist)

    if (albumArt != null) {
      views.setImageViewBitmap(R.id.widget_album_art, albumArt)
      views.setViewVisibility(R.id.widget_album_art, View.VISIBLE)
      views.setViewVisibility(R.id.widget_placeholder_icon, View.GONE)
    } else {
      views.setViewVisibility(R.id.widget_album_art, View.GONE)
      views.setViewVisibility(R.id.widget_placeholder_icon, View.VISIBLE)
    }

    views.setImageViewResource(
      R.id.widget_shuffle_icon,
      if (isShuffle) R.drawable.ic_widget_shuffle_on else R.drawable.ic_widget_shuffle_off,
    )
    views.setOnClickPendingIntent(R.id.widget_shuffle_button, intents.shuffle())
    views.setOnClickPendingIntent(R.id.widget_prev_button, intents.previous())

    views.setImageViewResource(
      R.id.widget_play_pause_icon,
      if (isPlaying) R.drawable.ic_widget_pause_bold_white
      else R.drawable.ic_widget_play_bold_white,
    )
    views.setOnClickPendingIntent(R.id.widget_play_pause_button, intents.playPause())
    views.setOnClickPendingIntent(R.id.widget_next_button, intents.next())

    val repeatIcon =
      when (repeatMode) {
        Player.REPEAT_MODE_ALL -> R.drawable.ic_widget_repeat_all
        Player.REPEAT_MODE_ONE -> R.drawable.ic_widget_repeat_one
        else -> R.drawable.ic_widget_repeat_off
      }
    views.setImageViewResource(R.id.widget_repeat_icon, repeatIcon)
    views.setOnClickPendingIntent(R.id.widget_repeat_button, intents.repeat())

    views.setOnClickPendingIntent(R.id.widget_album_art_container, intents.nowPlaying())
    views.setOnClickPendingIntent(R.id.widget_song_title, intents.nowPlaying())
    views.setOnClickPendingIntent(R.id.widget_artist_name, intents.nowPlaying())
  }

  private fun bindProgressLevel(
    views: RemoteViews,
    progressViewId: Int,
    duration: Long,
    currentPosition: Long,
  ) {
    val level =
      if (duration > 0) {
        ((currentPosition.toDouble() / duration.toDouble()) * 10000).toInt().coerceIn(0, 10000)
      } else {
        0
      }
    views.setInt(progressViewId, "setImageLevel", level)
  }

  private fun bindProgressWithTimestamps(
    views: RemoteViews,
    duration: Long,
    currentPosition: Long,
  ) {
    bindProgressLevel(views, R.id.widget_progress_fill, duration, currentPosition)
    if (duration > 0) {
      views.setTextViewText(R.id.widget_time_current, formatDuration(currentPosition))
      views.setTextViewText(R.id.widget_time_duration, formatDuration(duration))
    } else {
      views.setTextViewText(R.id.widget_time_current, "0:00")
      views.setTextViewText(R.id.widget_time_duration, "0:00")
    }
  }

  private fun resolveMoodLabel(mood: CatMood): String {
    val (resId, fallback) =
      when (mood) {
        CatMood.CONTENT -> R.string.desk_buddy_mood_content to "Chill"
        CatMood.HAPPY -> R.string.desk_buddy_mood_happy to "Happy"
        CatMood.GROOVY -> R.string.desk_buddy_mood_groovy to "Grooving"
        CatMood.COZY -> R.string.desk_buddy_mood_cozy to "Cozy"
        CatMood.SLEEPY -> R.string.desk_buddy_mood_sleepy to "Sleepy"
      }
    // Robolectric runs without packaged Android resources in this module; fall back cleanly in tests.
    return runCatching { context.getString(resId) }.getOrDefault(fallback)
  }

  private fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
  }
}
