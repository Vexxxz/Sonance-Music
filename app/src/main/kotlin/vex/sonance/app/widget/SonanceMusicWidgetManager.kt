/** Metrolist Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.util.SizeF
import android.widget.RemoteViews
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vex.sonance.app.R
import vex.sonance.app.buddy.CatAnimationState
import vex.sonance.app.buddy.CatFurPalette
import vex.sonance.app.buddy.CatModelStyle
import vex.sonance.app.buddy.DeskBuddyController
import vex.sonance.app.buddy.PixelCatRenderer
import vex.sonance.app.buddy.ResolvedCatProps
import vex.sonance.app.db.MusicDatabase

data class WidgetQueueItem(
  val index: Int,
  val title: String,
  val artist: String,
  val isCurrent: Boolean,
)

/**
 * Coordinates updates across all Sonance home-screen playback widgets, delegating artwork
 * rendering, intent wiring, and layout construction to package-local helpers.
 */
@Singleton
class SonanceMusicWidgetManager
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val database: MusicDatabase,
  private val playlistWidgetManager: PlaylistWidgetManager,
  private val deskBuddyController: DeskBuddyController,
) {
  private val artworkRenderer = WidgetArtworkRenderer(context)
  private val intentFactory = WidgetIntentFactory(context)
  private val viewBuilders = SonanceWidgetViewBuilders(context, artworkRenderer, intentFactory)
  private var cachedCatKey: CatBitmapKey? = null
  private var cachedCatBitmap: Bitmap? = null

  private data class CatBitmapKey(
    val animation: CatAnimationState,
    val palette: CatFurPalette,
    val modelStyle: CatModelStyle,
    val props: ResolvedCatProps,
  )

  fun clearMemoryCaches() {
    artworkRenderer.clearCachedBitmaps()
    cachedCatKey = null
    cachedCatBitmap = null
  }

  private fun bitmapVinylRotation(vinylAngle: Float): Float =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0f else vinylAngle

  private fun resolveCachedCatBitmap(
    animation: CatAnimationState,
    palette: CatFurPalette,
    modelStyle: CatModelStyle,
    props: ResolvedCatProps,
  ): Bitmap {
    val key = CatBitmapKey(animation, palette, modelStyle, props)
    val existing = cachedCatBitmap
    if (existing != null && cachedCatKey == key) {
      return existing
    }
    return PixelCatRenderer.renderToBitmap(
      animation = animation,
      palette = palette,
      props = props,
      pixelScale = 8,
      modelStyle = modelStyle,
    ).also { rendered ->
      cachedCatKey = key
      cachedCatBitmap = rendered
    }
  }

  private val widgetReceivers =
    listOf(
      MusicWidgetReceiver::class.java,
      TurntableWidgetReceiver::class.java,
      SonanceModernWidgetReceiver::class.java,
      SonanceSquareWidgetReceiver::class.java,
      SonanceShowcaseWidgetReceiver::class.java,
      SonanceSlimWidgetReceiver::class.java,
      SonanceVinylWidgetReceiver::class.java,
      SonanceVintageWidgetReceiver::class.java,
      SonanceDeskBuddyWidgetReceiver::class.java,
      SonanceAdaptiveWidgetReceiver::class.java,
    )

  private fun hasAnyPlaybackWidget(appWidgetManager: AppWidgetManager): Boolean =
    widgetReceivers.any { receiverClass ->
      appWidgetManager.getAppWidgetIds(ComponentName(context, receiverClass)).isNotEmpty()
    }

  suspend fun updateWidgets(
    title: String,
    artist: String,
    artworkUri: String?,
    isPlaying: Boolean,
    isLiked: Boolean,
    duration: Long = 0,
    currentPosition: Long = 0,
    isShuffle: Boolean = false,
    repeatMode: Int = 0,
    isMuted: Boolean = false,
    queueItems: List<WidgetQueueItem> = emptyList(),
  ) {
    withContext(Dispatchers.Default) {
      val appWidgetManager = AppWidgetManager.getInstance(context)
      if (!hasAnyPlaybackWidget(appWidgetManager)) {
        playlistWidgetManager.updateWidgets(
          title = title,
          artist = artist,
          artworkUri = artworkUri,
          isPlaying = isPlaying,
          isLiked = isLiked,
          duration = duration,
          currentPosition = currentPosition,
        )
        return@withContext
      }
      val art = artworkRenderer.resolveArtwork(artworkUri)

    updatePerWidget(appWidgetManager, MusicWidgetReceiver::class.java) { widgetId ->
      val options = appWidgetManager.getAppWidgetOptions(widgetId)
      viewBuilders.createClassicForSize(
        options = options,
        title = title,
        artist = artist,
        albumArt = art.raw,
        isPlaying = isPlaying,
        isLiked = isLiked,
        duration = duration,
        currentPosition = currentPosition,
      )
    }

    updateSharedWidget(appWidgetManager, TurntableWidgetReceiver::class.java) {
      viewBuilders.createTurntable(art.circular, isPlaying)
    }
    updateSharedWidget(appWidgetManager, SonanceModernWidgetReceiver::class.java) {
      viewBuilders.createModernFlow(
        title,
        artist,
        art.rounded,
        isPlaying,
        isLiked,
        duration,
        currentPosition,
      )
    }
    updateSharedWidget(appWidgetManager, SonanceSquareWidgetReceiver::class.java) {
      viewBuilders.createCompactGlow(title, artist, art.rounded, isPlaying)
    }
    updateSharedWidget(appWidgetManager, SonanceShowcaseWidgetReceiver::class.java) {
      viewBuilders.createShowcaseCard(
        title,
        artist,
        art.banner,
        isPlaying,
        isLiked,
        duration,
        currentPosition,
      )
    }
    updateSharedWidget(appWidgetManager, SonanceSlimWidgetReceiver::class.java) {
      viewBuilders.createSlimStrip(title, artist, art.rounded, isPlaying, duration, currentPosition)
    }

    val vinylAngle =
      if (isPlaying && duration > 0) ((currentPosition % 1800L).toFloat() / 1800f * 360f) else 0f
    val bitmapAngle = bitmapVinylRotation(vinylAngle)

    updateSharedWidget(appWidgetManager, SonanceVinylWidgetReceiver::class.java) {
      val vinylDisc = artworkRenderer.createVinylDiscBitmap(art.raw, bitmapAngle, 320, false)
      viewBuilders.createVinylSquare(
        title,
        artist,
        vinylDisc,
        isPlaying,
        duration,
        currentPosition,
        vinylAngle,
      )
    }
    updateSharedWidget(appWidgetManager, SonanceVintageWidgetReceiver::class.java) {
      val vintageDisc = artworkRenderer.createVinylDiscBitmap(art.raw, bitmapAngle, 260, true)
      viewBuilders.createVintageTurntable(
        title,
        artist,
        vintageDisc,
        isPlaying,
        duration,
        currentPosition,
        vinylAngle,
      )
    }

    updateSharedWidget(appWidgetManager, SonanceDeskBuddyWidgetReceiver::class.java) {
      buildDeskBuddyViews(
        title = title,
        artist = artist,
        rawArt = art.raw,
        isPlaying = isPlaying,
        vinylAngle = vinylAngle,
      )
    }

    updateAdaptiveWidgets(
      appWidgetManager = appWidgetManager,
      title = title,
      artist = artist,
      art = art,
      isPlaying = isPlaying,
      isShuffle = isShuffle,
      repeatMode = repeatMode,
      queueItems = queueItems,
    )

    playlistWidgetManager.updateWidgets(
      title = title,
      artist = artist,
      artworkUri = artworkUri,
      isPlaying = isPlaying,
      isLiked = isLiked,
      duration = duration,
      currentPosition = currentPosition,
    )
    }
  }

  suspend fun updateDeskBuddyOnly(
    title: String,
    artist: String,
    artworkUri: String?,
    isPlaying: Boolean,
    duration: Long = 0,
    currentPosition: Long = 0,
  ) {
    withContext(Dispatchers.Default) {
      val appWidgetManager = AppWidgetManager.getInstance(context)
      val widgetIds =
        appWidgetManager.getAppWidgetIds(
          ComponentName(context, SonanceDeskBuddyWidgetReceiver::class.java)
        )
      if (widgetIds.isEmpty()) return@withContext
      val art = artworkRenderer.resolveArtwork(artworkUri)
      val vinylAngle =
        if (isPlaying && duration > 0) ((currentPosition % 1800L).toFloat() / 1800f * 360f) else 0f
      val views =
        buildDeskBuddyViews(
          title = title,
          artist = artist,
          rawArt = art.raw,
          isPlaying = isPlaying,
          vinylAngle = vinylAngle,
        )
      widgetIds.forEach { widgetId -> appWidgetManager.updateAppWidget(widgetId, views) }
    }
  }

  private fun buildDeskBuddyViews(
    title: String,
    artist: String,
    rawArt: android.graphics.Bitmap?,
    isPlaying: Boolean,
    vinylAngle: Float,
  ): RemoteViews {
    val vinylDisc =
      artworkRenderer.createVinylDiscBitmap(rawArt, bitmapVinylRotation(vinylAngle), 240, false)
    // Always render the user's chosen cat on the home-screen widget even if in-app overlay is hidden.
    val buddySnap = deskBuddyController.currentSnapshot()
    val catBitmap =
      resolveCachedCatBitmap(
        animation = buddySnap.animation,
        palette = buddySnap.state.furPalette,
        modelStyle = buddySnap.state.modelStyle,
        props = buddySnap.resolvedProps,
      )
    val defaultCatName = context.getString(R.string.desk_buddy_default_cat_name)
    return viewBuilders.createDeskBuddy(
      title = title,
      artist = artist,
      vinylDisc = vinylDisc,
      catBitmap = catBitmap,
      level = buddySnap.level,
      mood = buddySnap.mood,
      isPlaying = isPlaying,
      vinylAngle = vinylAngle,
      catName = buddySnap.state.resolvedCatName(defaultCatName),
    )
  }

  private inline fun updateSharedWidget(
    appWidgetManager: AppWidgetManager,
    receiverClass: Class<*>,
    buildViews: () -> RemoteViews,
  ) {
    val widgetIds = appWidgetManager.getAppWidgetIds(ComponentName(context, receiverClass))
    if (widgetIds.isEmpty()) return
    val views = buildViews()
    widgetIds.forEach { widgetId -> appWidgetManager.updateAppWidget(widgetId, views) }
  }

  private inline fun updatePerWidget(
    appWidgetManager: AppWidgetManager,
    receiverClass: Class<*>,
    buildViews: (Int) -> RemoteViews,
  ) {
    val widgetIds = appWidgetManager.getAppWidgetIds(ComponentName(context, receiverClass))
    if (widgetIds.isEmpty()) return
    widgetIds.forEach { widgetId ->
      appWidgetManager.updateAppWidget(widgetId, buildViews(widgetId))
    }
  }

  private fun updateAdaptiveWidgets(
    appWidgetManager: AppWidgetManager,
    title: String,
    artist: String,
    art: WidgetArtworkBundle,
    isPlaying: Boolean,
    isShuffle: Boolean,
    repeatMode: Int,
    queueItems: List<WidgetQueueItem>,
  ) {
    val widgetIds =
      appWidgetManager.getAppWidgetIds(
        ComponentName(context, SonanceAdaptiveWidgetReceiver::class.java)
      )
    if (widgetIds.isEmpty()) return

    AdaptiveQueueWidgetService.queueData = queueItems
    val adaptiveAlbumArt = art.raw?.let { artworkRenderer.getRoundedCornerBitmap(it, 28f) }

    widgetIds.forEach { widgetId ->
      val options = appWidgetManager.getAppWidgetOptions(widgetId)
      val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 100)
      val compactViews =
        viewBuilders.createAdaptiveCompact(
          title,
          artist,
          adaptiveAlbumArt,
          isPlaying,
          isShuffle,
          repeatMode,
        )
      val expandedViews =
        viewBuilders.createAdaptiveExpanded(
          widgetId,
          title,
          artist,
          adaptiveAlbumArt,
          isPlaying,
          isShuffle,
          repeatMode,
        )

      val finalViews =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          RemoteViews(
            mapOf(
              SizeF(200f, 80f) to compactViews,
              SizeF(200f, 150f) to expandedViews,
            )
          )
        } else {
          if (minHeight >= 130) expandedViews else compactViews
        }

      appWidgetManager.updateAppWidget(widgetId, finalViews)
      appWidgetManager.notifyAppWidgetViewDataChanged(widgetId, R.id.widget_queue_list)
    }
  }
}
