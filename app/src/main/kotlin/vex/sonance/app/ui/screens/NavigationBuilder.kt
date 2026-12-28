package vex.sonance.app.ui.screens

import android.app.Activity
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog
import androidx.navigation.navArgument
import dagger.hilt.android.EntryPointAccessors
import vex.sonance.app.cloud.CloudEntryPoint
import vex.sonance.app.constants.DarkModeKey
import vex.sonance.app.constants.PureBlackKey
import vex.sonance.app.constants.SonanceThemeKey
import vex.sonance.app.system.changelog.ChangelogScreen
import vex.sonance.app.system.commitscreen.CommitScreen
import vex.sonance.app.system.updater.UpdateScreen
import vex.sonance.app.ui.screens.ambient.AmbientModeScreen
import vex.sonance.app.ui.screens.artist.ArtistAlbumsScreen
import vex.sonance.app.ui.screens.artist.ArtistItemsScreen
import vex.sonance.app.ui.screens.artist.ArtistScreen
import vex.sonance.app.ui.screens.artist.ArtistSongsScreen
import vex.sonance.app.ui.screens.equalizer.EqScreen
import vex.sonance.app.ui.screens.equalizer.axion.AxionEqScreen
import vex.sonance.app.ui.screens.generate.GenerateScreen
import vex.sonance.app.ui.screens.library.LibraryScreen
import vex.sonance.app.ui.screens.library.LocalSongScreen
import vex.sonance.app.ui.screens.playlist.AutoPlaylistScreen
import vex.sonance.app.ui.screens.playlist.BottomPlaylistScreen
import vex.sonance.app.ui.screens.playlist.CachePlaylistScreen
import vex.sonance.app.ui.screens.playlist.LocalPlaylistScreen
import vex.sonance.app.ui.screens.playlist.OnlinePlaylistScreen
import vex.sonance.app.ui.screens.playlist.SpotifyPlaylistDetailScreen
import vex.sonance.app.ui.screens.playlist.TopPlaylistScreen
import vex.sonance.app.ui.screens.podcast.PodcastVideoScreen
import vex.sonance.app.ui.screens.recognition.RecognitionHistoryScreen
import vex.sonance.app.ui.screens.recognition.RecognitionScreen
import vex.sonance.app.ui.screens.search.OnlineSearchResult
import vex.sonance.app.ui.screens.search.SearchScreen
import vex.sonance.app.ui.screens.settings.AboutScreen
import vex.sonance.app.ui.screens.settings.AccountSettingsScreen
import vex.sonance.app.ui.screens.settings.AdvancedSettingsScreen
import vex.sonance.app.ui.screens.settings.AiSettings
import vex.sonance.app.ui.screens.settings.AmbientSettingsScreen
import vex.sonance.app.ui.screens.settings.AppearanceSettings
import vex.sonance.app.ui.screens.settings.BackupAndRestore
import vex.sonance.app.ui.screens.settings.BlockedArtistsScreen
import vex.sonance.app.ui.screens.settings.ContentSettings
import vex.sonance.app.ui.screens.settings.DarkMode
import vex.sonance.app.ui.screens.settings.DiscordExperimental
import vex.sonance.app.ui.screens.settings.DiscordSettings
import vex.sonance.app.ui.screens.settings.ExtensionSettingsScreen
import vex.sonance.app.ui.screens.settings.FontSelectionScreen
import vex.sonance.app.ui.screens.settings.GlassEffectSettings
import vex.sonance.app.ui.screens.settings.HapticsSettings
import vex.sonance.app.ui.screens.settings.LastFMSettingsScreen
import vex.sonance.app.ui.screens.settings.PlayerSettings
import vex.sonance.app.ui.screens.settings.PrivacySettings
import vex.sonance.app.ui.screens.settings.SettingsScreen
import vex.sonance.app.ui.screens.settings.StorageSettings
import vex.sonance.app.ui.screens.settings.ThemeScreen
import vex.sonance.app.ui.screens.settings.UpdateSettings
import vex.sonance.app.ui.screens.settings.UptimeScreen
import vex.sonance.app.ui.screens.settings.YouTubeMusicSettingsScreen
import vex.sonance.app.ui.screens.settings.cloud.JellyfinDashboardScreen
import vex.sonance.app.ui.screens.settings.cloud.JellyfinLoginScreen
import vex.sonance.app.ui.screens.settings.cloud.NavidromeDashboardScreen
import vex.sonance.app.ui.screens.settings.cloud.NavidromeLoginScreen
import vex.sonance.app.ui.screens.settings.integrations.ListenTogetherSettings
import vex.sonance.app.ui.screens.wrapped.WrappedScreen
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.SonanceThemeId
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.utils.rememberPreference
import vex.sonance.innertube.pages.PodcastPage

/**
 * Registers the full Sonance navigation graph across main, detail, playlist, settings, and utility
 * destinations.
 */
@OptIn(ExperimentalMaterial3Api::class)
fun NavGraphBuilder.navigationBuilder(
  navController: NavHostController,
  scrollBehavior: TopAppBarScrollBehavior,
  activity: Activity,
  snackbarHostState: SnackbarHostState,
  reducedMotion: Boolean = false,
) {
  registerMainAndSocialRoutes(navController, snackbarHostState, reducedMotion)
  registerBrowseAndDetailRoutes(navController, scrollBehavior, reducedMotion)
  registerPlaylistRoutes(navController, scrollBehavior)
  registerSettingsRoutes(navController, scrollBehavior, activity, snackbarHostState)
  registerCloudRoutes(navController)
  registerUtilityRoutes(navController, reducedMotion)
}

private fun NavGraphBuilder.registerMainAndSocialRoutes(
  navController: NavHostController,
  snackbarHostState: SnackbarHostState,
  reducedMotion: Boolean,
) {
  composable(Screens.Home.route) {
    HomeScreen(navController = navController, snackbarHostState = snackbarHostState)
  }

  composable(Screens.Search.route) {
    SearchScreen(navController = navController, pureBlack = rememberPureBlackSearchTheme())
  }

  // Alias route so navigations targeting "search" resolve cleanly
  composable("search") {
    SearchScreen(navController = navController, pureBlack = rememberPureBlackSearchTheme())
  }

  composable(Screens.Library.route) { LibraryScreen(navController) }

  composable(Screens.ListenTogether.route) {
    ListenTogetherScreen(navController, showTopBar = false)
  }

  composable(route = "listen_together_from_topbar") {
    ListenTogetherScreen(navController, showTopBar = true)
  }

  composable("listen_together/chat") { CommentTogetherScreen(navController) }
  composable("history") { HistoryScreen(navController) }
  composable(
    route = "ambient_mode",
    enterTransition = { SonanceStageTokens.motion.modalScaleEnter(reducedMotion) },
    exitTransition = { SonanceStageTokens.motion.modalScaleExit(reducedMotion) },
    popEnterTransition = { SonanceStageTokens.motion.modalScaleEnter(reducedMotion) },
    popExitTransition = { SonanceStageTokens.motion.modalScaleExit(reducedMotion) },
  ) {
    AmbientModeScreen(navController)
  }

  composable(
    route = "podcast_video",
    enterTransition = { fadeIn(tween(if (reducedMotion) 90 else 280)) },
    exitTransition = { fadeOut(tween(if (reducedMotion) 80 else 240)) },
    popEnterTransition = { fadeIn(tween(if (reducedMotion) 90 else 280)) },
    popExitTransition = { fadeOut(tween(if (reducedMotion) 80 else 240)) },
  ) {
    PodcastVideoScreen(navController)
  }

  composable("local_songs") { LocalSongScreen(navController) }
  composable("stats") { StatsScreen(navController) }
  composable(
    route = "wrapped",
    enterTransition = { SonanceStageTokens.motion.modalScaleEnter(reducedMotion) },
    exitTransition = { SonanceStageTokens.motion.modalScaleExit(reducedMotion) },
    popEnterTransition = { SonanceStageTokens.motion.modalScaleEnter(reducedMotion) },
    popExitTransition = { SonanceStageTokens.motion.modalScaleExit(reducedMotion) },
  ) {
    WrappedScreen(navController)
  }
}

@OptIn(ExperimentalMaterial3Api::class)
private fun NavGraphBuilder.registerBrowseAndDetailRoutes(
  navController: NavHostController,
  scrollBehavior: TopAppBarScrollBehavior,
  reducedMotion: Boolean,
) {
  composable("mood_and_genres") { MoodAndGenresScreen(navController, scrollBehavior) }
  composable("account") { AccountScreen(navController, scrollBehavior) }
  composable("new_release") { NewReleaseScreen(navController, scrollBehavior) }
  composable("charts_screen") { ChartsScreen(navController) }

  composable(
    route = "browse/{browseId}",
    arguments = listOf(stringArg("browseId")),
  ) { backStackEntry ->
    BrowseScreen(navController, scrollBehavior, backStackEntry.arguments?.getString("browseId"))
  }

  composable(
    route = "search/{query}",
    arguments = listOf(stringArg("query")),
    enterTransition = {
      if (reducedMotion) fadeIn(tween(90))
      else scaleIn(animationSpec = tween(260), initialScale = 0.94f) + fadeIn(tween(240))
    },
    exitTransition = {
      if (reducedMotion) fadeOut(tween(80))
      else if (targetState.destination.route?.startsWith("search/") == true) {
        fadeOut(tween(200))
      } else {
        scaleOut(animationSpec = tween(240), targetScale = 0.96f) + fadeOut(tween(200))
      }
    },
    popEnterTransition = {
      if (reducedMotion) fadeIn(tween(90))
      else if (initialState.destination.route?.startsWith("search/") == true) {
        fadeIn(tween(240))
      } else {
        scaleIn(animationSpec = tween(260), initialScale = 0.96f) + fadeIn(tween(240))
      }
    },
    popExitTransition = {
      if (reducedMotion) fadeOut(tween(80))
      else scaleOut(animationSpec = tween(240), targetScale = 0.94f) + fadeOut(tween(200))
    },
  ) {
    OnlineSearchResult(navController)
  }

  composable(
    route = "album/{albumId}",
    arguments = listOf(stringArg("albumId")),
  ) {
    AlbumScreen(navController, scrollBehavior)
  }

  composable(
    route = "artist/{artistId}",
    arguments = listOf(stringArg("artistId")),
  ) { backStackEntry ->
    // A podcast episode's "artist" is its show (an MPSP browse id), which maps to a playlist.
    val artistId = backStackEntry.arguments?.getString("artistId")
    if (PodcastPage.isShowBrowseId(artistId)) {
      LaunchedEffect(artistId) {
        navController.navigate("online_playlist/${PodcastPage.showId(artistId!!)}") {
          popUpTo(backStackEntry.destination.id) { inclusive = true }
        }
      }
    } else {
      ArtistScreen(navController, scrollBehavior)
    }
  }

  composable(
    route = "artist/{artistId}/songs",
    arguments = listOf(stringArg("artistId")),
  ) {
    ArtistSongsScreen(navController, scrollBehavior)
  }

  composable(
    route = "artist/{artistId}/albums",
    arguments = listOf(stringArg("artistId")),
  ) {
    ArtistAlbumsScreen(navController, scrollBehavior)
  }

  composable(
    route = "artist/{artistId}/items?browseId={browseId}?params={params}",
    arguments =
      listOf(
        stringArg("artistId"),
        stringArg("browseId", nullable = true),
        stringArg("params", nullable = true),
      ),
  ) {
    ArtistItemsScreen(navController, scrollBehavior)
  }

  composable(
    route = "youtube_browse/{browseId}?params={params}",
    arguments =
      listOf(
        stringArg("browseId", nullable = true),
        stringArg("params", nullable = true),
      ),
  ) {
    YouTubeBrowseScreen(navController)
  }
}

@OptIn(ExperimentalMaterial3Api::class)
private fun NavGraphBuilder.registerPlaylistRoutes(
  navController: NavHostController,
  scrollBehavior: TopAppBarScrollBehavior,
) {
  composable(
    route = "online_playlist/{playlistId}",
    arguments = listOf(stringArg("playlistId")),
  ) {
    OnlinePlaylistScreen(navController, scrollBehavior)
  }

  composable(
    route = "spotify_playlist/{playlistId}?title={title}&cover={cover}",
    arguments =
      listOf(
        stringArg("playlistId"),
        navArgument("title") {
          type = NavType.StringType
          defaultValue = "Playlist"
        },
        navArgument("cover") {
          type = NavType.StringType
          defaultValue = ""
        },
      ),
  ) { backStackEntry ->
    val playlistId = backStackEntry.arguments?.getString("playlistId") ?: return@composable
    val title = backStackEntry.arguments?.getString("title") ?: "Playlist"
    val cover = backStackEntry.arguments?.getString("cover") ?: ""
    SpotifyPlaylistDetailScreen(
      navController = navController,
      scrollBehavior = scrollBehavior,
      playlistId = playlistId,
      playlistTitle = title,
      playlistCover = cover,
    )
  }

  composable(
    route = "local_playlist/{playlistId}",
    arguments = listOf(stringArg("playlistId")),
  ) {
    LocalPlaylistScreen(navController, scrollBehavior)
  }

  composable(
    route = "auto_playlist/{playlist}",
    arguments = listOf(stringArg("playlist")),
  ) {
    AutoPlaylistScreen(navController, scrollBehavior)
  }

  composable(
    route = "cache_playlist/{playlist}",
    arguments = listOf(stringArg("playlist")),
  ) {
    CachePlaylistScreen(navController, scrollBehavior)
  }

  composable(
    route = "top_playlist/{top}",
    arguments = listOf(stringArg("top")),
  ) {
    TopPlaylistScreen(navController, scrollBehavior)
  }

  composable(
    route = "bottom_playlist/{bottom}",
    arguments = listOf(stringArg("bottom")),
  ) {
    BottomPlaylistScreen(navController, scrollBehavior)
  }
}

@OptIn(ExperimentalMaterial3Api::class)
private fun NavGraphBuilder.registerSettingsRoutes(
  navController: NavHostController,
  scrollBehavior: TopAppBarScrollBehavior,
  activity: Activity,
  snackbarHostState: SnackbarHostState,
) {
  composable("settings") { SettingsScreen(navController, scrollBehavior) }
  composable("settings/advanced") { AdvancedSettingsScreen(navController, scrollBehavior) }
  composable("blocked_artists") { BlockedArtistsScreen(navController) }
  composable("ambient_settings") { AmbientSettingsScreen(navController) }
  composable("settings/appearance/theme") { ThemeScreen(navController) }
  composable("settings/appearance/app_icon") { ThemeScreen(navController) }
  composable("settings/appearance/font") { FontSelectionScreen(navController, scrollBehavior) }
  composable("settings/listening_summary") { ListeningSummaryScreen(navController) }
  composable("settings/appearance/liquidglass") {
    GlassEffectSettings(navController, scrollBehavior)
  }
  composable("uptime") { UptimeScreen(navController, scrollBehavior) }
  composable("settings/equalizer") { AxionEqScreen(onBackClick = { navController.navigateUp() }) }
  composable("settings/audio") { AxionEqScreen(onBackClick = { navController.navigateUp() }) }
  composable("settings/extensions") { ExtensionSettingsScreen(navController, scrollBehavior) }
  composable("settings/discord") { DiscordSettings(navController, scrollBehavior) }
  composable("settings/lastfm") { LastFMSettingsScreen(navController) }
  composable("settings/discord/experimental") { DiscordExperimental(navController) }
  composable("settings/spotify_import") { SpotifyImportScreen(navController) }
  composable("settings/youtube_music") { YouTubeMusicSettingsScreen(navController, scrollBehavior) }
  composable("settings/integrations/listen_together") {
    ListenTogetherSettings(navController, scrollBehavior)
  }
  composable("settings/changelog") { ChangelogScreen(navController, scrollBehavior) }
  composable("settings/commits") { CommitScreen(navController, scrollBehavior) }

  composable(
    route = "detailed_listening_history/{startTimestamp}",
    arguments = listOf(stringArg("startTimestamp")),
  ) {
    DetailedListeningHistoryScreen(navController)
  }

  highlightableRoute("settings/update") { key ->
    UpdateSettings(navController, scrollBehavior, highlightKey = key)
  }
  highlightableRoute("settings/account") { key ->
    AccountSettingsScreen(navController, scrollBehavior, highlightKey = key)
  }
  highlightableRoute("settings/integrations", defaultHighlightKey = "Integrations") { key ->
    AccountSettingsScreen(navController, scrollBehavior, highlightKey = key)
  }
  highlightableRoute("settings/appearance") { key ->
    AppearanceSettings(
      navController,
      scrollBehavior,
      activity,
      snackbarHostState,
      highlightKey = key,
    )
  }
  highlightableRoute("settings/appearance/haptics") { key ->
    HapticsSettings(
      navController = navController,
      scrollBehavior = scrollBehavior,
      activity = activity,
      snackbarHostState = snackbarHostState,
      highlightKey = key,
    )
  }
  highlightableRoute("settings/content") { key ->
    ContentSettings(navController, scrollBehavior, highlightKey = key)
  }
  highlightableRoute("settings/ai") { key ->
    AiSettings(navController, scrollBehavior, highlightKey = key)
  }
  highlightableRoute("settings/player") { key ->
    PlayerSettings(navController, scrollBehavior, highlightKey = key)
  }
  highlightableRoute("settings/privacy") { key ->
    PrivacySettings(navController, scrollBehavior, highlightKey = key)
  }
  highlightableRoute("settings/backup_restore") { key ->
    BackupAndRestore(navController, scrollBehavior, highlightKey = key)
  }
  highlightableRoute("settings/about") { key ->
    AboutScreen(navController, scrollBehavior, highlightKey = key)
  }

  composable(
    route =
      "settings/storage?autoOpenExportPicker={autoOpenExportPicker}&highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("autoOpenExportPicker") {
          type = NavType.BoolType
          defaultValue = false
        },
        stringArg("highlightKey", nullable = true),
      ),
  ) { backStackEntry ->
    val autoOpenExportPicker = backStackEntry.arguments?.getBoolean("autoOpenExportPicker") ?: false
    StorageSettings(
      navController = navController,
      scrollBehavior = scrollBehavior,
      autoOpenExportPicker = autoOpenExportPicker,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }
}

private fun NavGraphBuilder.registerCloudRoutes(navController: NavHostController) {
  composable("settings/navidrome_login") {
    val entryPoint = rememberCloudEntryPoint()
    NavidromeLoginScreen(navController, entryPoint.navidromeRepository())
  }
  composable("settings/navidrome_dashboard") {
    val entryPoint = rememberCloudEntryPoint()
    NavidromeDashboardScreen(navController, entryPoint.navidromeRepository())
  }
  composable("settings/jellyfin_login") {
    val entryPoint = rememberCloudEntryPoint()
    JellyfinLoginScreen(navController, entryPoint.jellyfinRepository())
  }
  composable("settings/jellyfin_dashboard") {
    val entryPoint = rememberCloudEntryPoint()
    JellyfinDashboardScreen(navController, entryPoint.jellyfinRepository())
  }
}

private fun NavGraphBuilder.registerUtilityRoutes(
  navController: NavHostController,
  reducedMotion: Boolean,
) {
  composable("update") { UpdateScreen(navController) }

  composable(
    route = "login?switchChannel={switchChannel}",
    arguments =
      listOf(
        navArgument("switchChannel") {
          type = NavType.BoolType
          defaultValue = false
        }
      ),
  ) { backStackEntry ->
    LoginScreen(
      navController = navController,
      isSwitchingChannel = backStackEntry.arguments?.getBoolean("switchChannel") ?: false,
    )
  }

  dialog("equalizer") { EqScreen(navController = navController) }
  composable(
    route = "recognition",
    enterTransition = { SonanceStageTokens.motion.modalScaleEnter(reducedMotion) },
    exitTransition = { SonanceStageTokens.motion.modalScaleExit(reducedMotion) },
    popEnterTransition = { SonanceStageTokens.motion.modalScaleEnter(reducedMotion) },
    popExitTransition = { SonanceStageTokens.motion.modalScaleExit(reducedMotion) },
  ) {
    RecognitionScreen(navController)
  }
  composable(
    route = "recognition_history",
    enterTransition = { SonanceStageTokens.motion.settingsPushEnter(reducedMotion) },
    exitTransition = { SonanceStageTokens.motion.settingsBackdropExit(reducedMotion) },
    popEnterTransition = { SonanceStageTokens.motion.settingsBackdropPopEnter(reducedMotion) },
    popExitTransition = { SonanceStageTokens.motion.settingsPushPopExit(reducedMotion) },
  ) {
    RecognitionHistoryScreen(navController)
  }
  composable(
    route = "generate",
    enterTransition = { SonanceStageTokens.motion.modalScaleEnter(reducedMotion) },
    exitTransition = { SonanceStageTokens.motion.modalScaleExit(reducedMotion) },
    popEnterTransition = { SonanceStageTokens.motion.modalScaleEnter(reducedMotion) },
    popExitTransition = { SonanceStageTokens.motion.modalScaleExit(reducedMotion) },
  ) {
    GenerateScreen(navController)
  }
}

private fun stringArg(name: String, nullable: Boolean = false) =
  navArgument(name) {
    type = NavType.StringType
    this.nullable = nullable
  }

private fun NavGraphBuilder.highlightableRoute(
  baseRoute: String,
  defaultHighlightKey: String? = null,
  content: @Composable (highlightKey: String?) -> Unit,
) {
  composable(
    route = "$baseRoute?highlightKey={highlightKey}",
    arguments = listOf(stringArg("highlightKey", nullable = true)),
  ) { backStackEntry ->
    content(backStackEntry.arguments?.getString("highlightKey") ?: defaultHighlightKey)
  }
}

@Composable
private fun rememberCloudEntryPoint(): CloudEntryPoint {
  val appContext = LocalContext.current.applicationContext
  return remember(appContext) {
    EntryPointAccessors.fromApplication(appContext, CloudEntryPoint::class.java)
  }
}

@Composable
private fun rememberPureBlackSearchTheme(): Boolean {
  val pureBlackEnabled by rememberPreference(PureBlackKey, defaultValue = false)
  val sonanceThemeValue by
    rememberPreference(SonanceThemeKey, defaultValue = SonanceThemeId.OBSIDIAN.name)
  val darkTheme by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)
  val systemDark = isSystemInDarkTheme()
  val useDarkTheme =
    remember(darkTheme, systemDark) {
      if (darkTheme == DarkMode.AUTO) systemDark else darkTheme == DarkMode.ON
    }
  return remember(pureBlackEnabled, useDarkTheme, sonanceThemeValue) {
    pureBlackEnabled && useDarkTheme && sonanceThemeValue == SonanceThemeId.OBSIDIAN.name
  }
}
