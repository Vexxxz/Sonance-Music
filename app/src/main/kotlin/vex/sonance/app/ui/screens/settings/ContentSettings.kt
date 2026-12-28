/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.ui.screens.settings

import android.content.Context
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import androidx.navigation.NavController
import java.net.Proxy
import java.util.Locale
import kotlin.math.roundToInt
import vex.sonance.app.R
import vex.sonance.app.constants.AlbumCanvasEnabledKey
import vex.sonance.app.constants.AppLanguageKey
import vex.sonance.app.constants.ContentCountryKey
import vex.sonance.app.constants.ContentLanguageKey
import vex.sonance.app.constants.CountryCodeToName
import vex.sonance.app.constants.EnableBetterLyricsKey
import vex.sonance.app.constants.EnableCronetKey
import vex.sonance.app.constants.EnableKugouKey
import vex.sonance.app.constants.EnableLrcLibKey
import vex.sonance.app.constants.EnablePaxsenixKey
import vex.sonance.app.constants.EnableSimpMusicKey
import vex.sonance.app.constants.EnableYouLyPlusKey
import vex.sonance.app.constants.ForceOpusKey
import vex.sonance.app.constants.HideExplicitKey
import vex.sonance.app.constants.HideVideoSongsKey
import vex.sonance.app.constants.HideYoutubeShortsKey
import vex.sonance.app.constants.IpVersionKey
import vex.sonance.app.constants.LanguageCodeToName
import vex.sonance.app.constants.LyricsProviderOrderKey
import vex.sonance.app.constants.LyricsRomanizeAsMainKey
import vex.sonance.app.constants.LyricsRomanizeBelarusianKey
import vex.sonance.app.constants.LyricsRomanizeBulgarianKey
import vex.sonance.app.constants.LyricsRomanizeChineseKey
import vex.sonance.app.constants.LyricsRomanizeHindiKey
import vex.sonance.app.constants.LyricsRomanizeJapaneseKey
import vex.sonance.app.constants.LyricsRomanizeKoreanKey
import vex.sonance.app.constants.LyricsRomanizeKyrgyzKey
import vex.sonance.app.constants.LyricsRomanizeMacedonianKey
import vex.sonance.app.constants.LyricsRomanizePunjabiKey
import vex.sonance.app.constants.LyricsRomanizeRussianKey
import vex.sonance.app.constants.LyricsRomanizeSerbianKey
import vex.sonance.app.constants.LyricsRomanizeUkrainianKey
import vex.sonance.app.constants.ProxyEnabledKey
import vex.sonance.app.constants.ProxyPasswordKey
import vex.sonance.app.constants.ProxyTypeKey
import vex.sonance.app.constants.ProxyUrlKey
import vex.sonance.app.constants.ProxyUsernameKey
import vex.sonance.app.constants.QuickPicks
import vex.sonance.app.constants.QuickPicksKey
import vex.sonance.app.constants.RandomizeHomeOrderKey
import vex.sonance.app.constants.RecommendationSource
import vex.sonance.app.constants.RecommendationSourceKey
import vex.sonance.app.constants.SYSTEM_DEFAULT
import vex.sonance.app.constants.ShowArtistBackgroundVideoKey
import vex.sonance.app.constants.ShowArtistDescriptionKey
import vex.sonance.app.constants.ShowArtistSubscriberCountKey
import vex.sonance.app.constants.ShowArtistVideoKey
import vex.sonance.app.constants.ShowMonthlyListenersKey
import vex.sonance.app.constants.ShowSpeedDialKey
import vex.sonance.app.constants.SponsorBlockEnabledKey
import vex.sonance.app.constants.SpotifySpDcKey
import vex.sonance.app.constants.TopSize
import vex.sonance.app.lyrics.LyricsProviderRegistry
import vex.sonance.app.ui.component.DefaultDialog
import vex.sonance.app.ui.component.DraggableLyricsProviderItem
import vex.sonance.app.ui.component.DraggableLyricsProviderList
import vex.sonance.app.ui.component.PlaybackLogsDialog
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageInputField
import vex.sonance.app.ui.component.StageMechanicalSwitch
import vex.sonance.app.ui.component.StageSegmentedTabs
import vex.sonance.app.ui.component.StageSettingsChoiceDialog
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsNavRow
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.component.StageSettingsSliderRow
import vex.sonance.app.ui.component.StageSettingsToggleRow
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.PlaybackLogManager
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.utils.setAppLocale
import vex.sonance.innertube.models.IpVersion

/**
 * Content preferences covering language, home curation, artist page, lyrics romanization, and
 * network.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContentSettings(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
  @Suppress("UNUSED_PARAMETER") highlightKey: String? = null,
) {
  val context = LocalContext.current

  val (spotifySpDc) = rememberPreference(SpotifySpDcKey, "")
  val (recommendationSource, onRecommendationSourceChange) =
    rememberEnumPreference(RecommendationSourceKey, RecommendationSource.YOUTUBE)

  LaunchedEffect(spotifySpDc, recommendationSource) {
    if (spotifySpDc.isBlank() && recommendationSource == RecommendationSource.SPOTIFY) {
      onRecommendationSourceChange(RecommendationSource.YOUTUBE)
    }
  }

  val (appLanguage, onAppLanguageChange) = rememberPreference(AppLanguageKey, SYSTEM_DEFAULT)
  val (contentLanguage, onContentLanguageChange) = rememberPreference(ContentLanguageKey, "system")
  val (contentCountry, onContentCountryChange) = rememberPreference(ContentCountryKey, "system")

  val (proxyEnabled, onProxyEnabledChange) = rememberPreference(ProxyEnabledKey, false)
  val (proxyType, onProxyTypeChange) = rememberEnumPreference(ProxyTypeKey, Proxy.Type.HTTP)
  val (proxyUrl, onProxyUrlChange) = rememberPreference(ProxyUrlKey, "host:port")
  val (proxyUsername, onProxyUsernameChange) = rememberPreference(ProxyUsernameKey, "username")
  val (proxyPassword, onProxyPasswordChange) = rememberPreference(ProxyPasswordKey, "password")

  val (enableKugou) = rememberPreference(EnableKugouKey, true)
  val (enableLrclib) = rememberPreference(EnableLrcLibKey, true)
  val (enableBetterLyrics) = rememberPreference(EnableBetterLyricsKey, true)
  val (enableSimpMusic) = rememberPreference(EnableSimpMusicKey, true)
  val (enableYouLyPlus) = rememberPreference(EnableYouLyPlusKey, true)
  val (enablePaxsenix) = rememberPreference(EnablePaxsenixKey, true)
  val (lyricsProviderOrder, onLyricsProviderOrderChange) =
    rememberPreference(LyricsProviderOrderKey, "")

  var showPlaybackLogsDialog by rememberSaveable { mutableStateOf(false) }
  var showProxyConfigurationDialog by rememberSaveable { mutableStateOf(false) }
  var showContentLanguageDialog by rememberSaveable { mutableStateOf(false) }
  var showContentCountryDialog by rememberSaveable { mutableStateOf(false) }
  var showAppLanguageDialog by rememberSaveable { mutableStateOf(false) }
  var showProviderPriorityDialog by rememberSaveable { mutableStateOf(false) }
  val playbackLogs by PlaybackLogManager.logs.collectAsState()

  if (showProxyConfigurationDialog) {
    ProxyConfigurationDialog(
      proxyType = proxyType,
      onProxyTypeChange = onProxyTypeChange,
      proxyUrl = proxyUrl,
      proxyUsername = proxyUsername,
      proxyPassword = proxyPassword,
      onSave = { url, user, password ->
        onProxyUrlChange(url)
        onProxyUsernameChange(user)
        onProxyPasswordChange(password)
        showProxyConfigurationDialog = false
      },
      onDismiss = { showProxyConfigurationDialog = false },
    )
  }

  if (showContentLanguageDialog) {
    val systemDefaultLabel = stringResource(R.string.system_default)
    StageSettingsChoiceDialog(
      title = stringResource(R.string.content_language),
      values = listOf(SYSTEM_DEFAULT) + LanguageCodeToName.keys,
      current = contentLanguage,
      valueText = { LanguageCodeToName.getOrElse(it) { systemDefaultLabel } },
      onSelect = {
        onContentLanguageChange(it)
        showContentLanguageDialog = false
      },
      onDismiss = { showContentLanguageDialog = false },
    )
  }

  if (showContentCountryDialog) {
    val systemDefaultLabel = stringResource(R.string.system_default)
    StageSettingsChoiceDialog(
      title = stringResource(R.string.content_country),
      values = listOf(SYSTEM_DEFAULT) + CountryCodeToName.keys,
      current = contentCountry,
      valueText = { CountryCodeToName.getOrElse(it) { systemDefaultLabel } },
      onSelect = {
        onContentCountryChange(it)
        showContentCountryDialog = false
      },
      onDismiss = { showContentCountryDialog = false },
    )
  }

  if (showAppLanguageDialog) {
    val systemDefaultLabel = stringResource(R.string.system_default)
    StageSettingsChoiceDialog(
      title = stringResource(R.string.app_language),
      values = listOf(SYSTEM_DEFAULT) + LanguageCodeToName.keys,
      current = appLanguage,
      valueText = { LanguageCodeToName.getOrElse(it) { systemDefaultLabel } },
      onSelect = { tag ->
        applyAppLanguage(context, tag, onAppLanguageChange)
        showAppLanguageDialog = false
      },
      onDismiss = { showAppLanguageDialog = false },
    )
  }

  if (showProviderPriorityDialog) {
    val enabledProviders =
      setOfNotNull(
        "LrcLib".takeIf { enableLrclib },
        "Kugou".takeIf { enableKugou },
        "BetterLyrics".takeIf { enableBetterLyrics },
        "SimpMusic".takeIf { enableSimpMusic },
        "YouLyPlus".takeIf { enableYouLyPlus },
        "Paxsenix".takeIf { enablePaxsenix },
      )
    LyricsProviderPriorityDialog(
      enabledProviders = enabledProviders,
      lyricsProviderOrder = lyricsProviderOrder,
      onOrderChanged = onLyricsProviderOrderChange,
      onDismiss = { showProviderPriorityDialog = false },
    )
  }

  if (showPlaybackLogsDialog) {
    PlaybackLogsDialog(
      logs = playbackLogs,
      onClear = { PlaybackLogManager.clearLogs() },
      onDismiss = { showPlaybackLogsDialog = false },
    )
  }

  StageSettingsScaffold(
    kicker = stringResource(R.string.language_and_region),
    title = stringResource(R.string.content),
    navController = navController,
  ) {
    LanguageAndRegionSection(
      appLanguage = appLanguage,
      contentLanguage = contentLanguage,
      contentCountry = contentCountry,
      onOpenAppLanguage = { showAppLanguageDialog = true },
      onOpenContentLanguage = { showContentLanguageDialog = true },
      onOpenContentCountry = { showContentCountryDialog = true },
    )

    HomeFiltersCurationSection(
      context = context,
      navController = navController,
      spotifySpDc = spotifySpDc,
      recommendationSource = recommendationSource,
      onRecommendationSourceChange = onRecommendationSourceChange,
    )

    ArtistPageSection()

    LyricsRomanizationSection(onOpenProviderPriority = { showProviderPriorityDialog = true })

    NetworkStreamingSection(
      proxyEnabled = proxyEnabled,
      onProxyEnabledChange = onProxyEnabledChange,
      proxyUrl = proxyUrl,
      onOpenProxyConfig = { showProxyConfigurationDialog = true },
      onOpenPlaybackLogs = { showPlaybackLogsDialog = true },
    )
  }
}

private fun applyAppLanguage(
  context: Context,
  languageTag: String,
  onAppLanguageChange: (String) -> Unit,
) {
  onAppLanguageChange(languageTag)
  val targetLocale =
    if (languageTag == SYSTEM_DEFAULT) Locale.getDefault() else Locale.forLanguageTag(languageTag)
  setAppLocale(context, targetLocale)
  try {
    val locales =
      if (languageTag == SYSTEM_DEFAULT) LocaleListCompat.getEmptyLocaleList()
      else LocaleListCompat.forLanguageTags(languageTag)
    AppCompatDelegate.setApplicationLocales(locales)
  } catch (_: Exception) {}
}

@Composable
private fun ProxyConfigurationDialog(
  proxyType: Proxy.Type,
  onProxyTypeChange: (Proxy.Type) -> Unit,
  proxyUrl: String,
  proxyUsername: String,
  proxyPassword: String,
  onSave: (url: String, username: String, password: String) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  var tempProxyUrl by rememberSaveable { mutableStateOf(proxyUrl) }
  var tempProxyUsername by rememberSaveable { mutableStateOf(proxyUsername) }
  var tempProxyPassword by rememberSaveable { mutableStateOf(proxyPassword) }
  var authEnabled by rememberSaveable {
    mutableStateOf(proxyUsername.isNotBlank() || proxyPassword.isNotBlank())
  }
  val proxyTypes = listOf(Proxy.Type.HTTP, Proxy.Type.SOCKS)

  DefaultDialog(
    onDismiss = onDismiss,
    title = {
      Text(
        text = stringResource(R.string.config_proxy),
        style = SonanceStageTokens.type.title.copy(fontSize = 18.sp),
        color = colors.inkPrimary,
      )
    },
    buttons = {
      StageActionButton(
        label = stringResource(R.string.cancel),
        onClick = onDismiss,
        tone = StageButtonTone.Ghost,
      )
      StageActionButton(
        label = stringResource(R.string.save),
        onClick = {
          onSave(
            tempProxyUrl,
            if (authEnabled) tempProxyUsername else "",
            if (authEnabled) tempProxyPassword else "",
          )
        },
        tone = StageButtonTone.Primary,
      )
    },
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = stringResource(R.string.proxy_type).uppercase(),
          style = SonanceStageTokens.type.microTag,
          color = colors.inkMuted,
        )
        StageSegmentedTabs(
          items = proxyTypes,
          selectedItem = if (proxyType in proxyTypes) proxyType else Proxy.Type.HTTP,
          onSelect = onProxyTypeChange,
          labelProvider = { it.name },
          modifier = Modifier.fillMaxWidth(),
        )
      }

      StageInputField(
        value = tempProxyUrl,
        onValueChange = { tempProxyUrl = it },
        placeholder = stringResource(R.string.proxy_url),
        singleLine = true,
      )

      StageSurfaceRow(
        onClick = {
          val next = !authEnabled
          authEnabled = next
          if (!next) {
            tempProxyUsername = ""
            tempProxyPassword = ""
          }
        },
      ) {
        Text(
          text = stringResource(R.string.enable_authentication),
          style = SonanceStageTokens.type.labelStrong,
          color = colors.inkPrimary,
          modifier = Modifier.weight(1f),
        )
        StageMechanicalSwitch(
          checked = authEnabled,
          onCheckedChange = {
            authEnabled = it
            if (!it) {
              tempProxyUsername = ""
              tempProxyPassword = ""
            }
          },
        )
      }

      AnimatedVisibility(visible = authEnabled) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          StageInputField(
            value = tempProxyUsername,
            onValueChange = { tempProxyUsername = it },
            placeholder = stringResource(R.string.proxy_username),
            singleLine = true,
          )
          StageInputField(
            value = tempProxyPassword,
            onValueChange = { tempProxyPassword = it },
            placeholder = stringResource(R.string.proxy_password),
            singleLine = true,
          )
        }
      }
    }
  }
}

@Composable
private fun LyricsProviderPriorityDialog(
  enabledProviders: Set<String>,
  lyricsProviderOrder: String,
  onOrderChanged: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val defaultOrder = LyricsProviderRegistry.getDefaultProviderOrder()
  val savedOrder = LyricsProviderRegistry.deserializeProviderOrder(lyricsProviderOrder)
  val normalizedOrder = savedOrder + defaultOrder.filter { it !in savedOrder }
  val lyricsIcon = painterResource(R.drawable.lyrics)
  val draggableItems = remember { mutableStateListOf<DraggableLyricsProviderItem>() }

  LaunchedEffect(normalizedOrder, enabledProviders) {
    draggableItems.clear()
    draggableItems.addAll(
      normalizedOrder
        .filter { it in enabledProviders }
        .map { name ->
          DraggableLyricsProviderItem(
            id = name,
            name = LyricsProviderRegistry.getDisplayName(name),
            icon = lyricsIcon,
          )
        }
    )
  }

  DefaultDialog(
    onDismiss = onDismiss,
    title = {
      Text(
        text = stringResource(R.string.lyrics_provider_priority),
        style = SonanceStageTokens.type.title.copy(fontSize = 18.sp),
        color = colors.inkPrimary,
      )
    },
    buttons = {
      StageActionButton(
        label = stringResource(R.string.close),
        onClick = onDismiss,
        tone = StageButtonTone.Primary,
      )
    },
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(
        text = stringResource(R.string.lyrics_provider_priority_desc),
        style = SonanceStageTokens.type.caption,
        color = colors.inkSecondary,
      )
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(280.dp)
            .clip(SonanceStageTokens.shapes.control)
            .background(colors.tray)
            .border(1.dp, colors.border, SonanceStageTokens.shapes.control),
      ) {
        DraggableLyricsProviderList(
          items = draggableItems,
          onItemsReordered = { reordered ->
            val enabledOrder = reordered.map { it.id }
            val rest = normalizedOrder.filter { it !in enabledProviders }
            onOrderChanged(LyricsProviderRegistry.serializeProviderOrder(enabledOrder + rest))
          },
          modifier = Modifier.fillMaxWidth().padding(12.dp),
        )
      }
    }
  }
}

@Composable
private fun LanguageAndRegionSection(
  appLanguage: String,
  contentLanguage: String,
  contentCountry: String,
  onOpenAppLanguage: () -> Unit,
  onOpenContentLanguage: () -> Unit,
  onOpenContentCountry: () -> Unit,
) {
  StageSettingsGroup(title = stringResource(R.string.language_and_region)) {
    StageSettingsNavRow(
      iconRes = R.drawable.language,
      title = stringResource(R.string.app_language),
      subtitle = stringResource(R.string.app_language_desc_ui),
      valueBadge = LanguageCodeToName.getOrElse(appLanguage) { stringResource(R.string.system_default) },
      onClick = onOpenAppLanguage,
    )
    StageSettingsNavRow(
      iconRes = R.drawable.language,
      title = stringResource(R.string.content_language),
      subtitle = stringResource(R.string.content_language_desc_ui),
      valueBadge =
        LanguageCodeToName.getOrElse(contentLanguage) { stringResource(R.string.system_default) },
      onClick = onOpenContentLanguage,
    )
    StageSettingsNavRow(
      iconRes = R.drawable.location_on,
      title = stringResource(R.string.content_country),
      subtitle = stringResource(R.string.content_country_desc_ui),
      valueBadge =
        CountryCodeToName.getOrElse(contentCountry) { stringResource(R.string.system_default) },
      onClick = onOpenContentCountry,
    )
  }
}

@Composable
private fun HomeFiltersCurationSection(
  context: Context,
  navController: NavController,
  spotifySpDc: String,
  recommendationSource: RecommendationSource,
  onRecommendationSourceChange: (RecommendationSource) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val (hideExplicit, onHideExplicitChange) = rememberPreference(HideExplicitKey, false)
  val (hideVideoSongs, onHideVideoSongsChange) = rememberPreference(HideVideoSongsKey, false)
  val (hideYoutubeShorts, onHideYoutubeShortsChange) =
    rememberPreference(HideYoutubeShortsKey, false)
  val (sponsorBlockEnabled, onSponsorBlockEnabledChange) =
    rememberPreference(SponsorBlockEnabledKey, false)
  val (lengthTop, onLengthTopChange) = rememberPreference(TopSize, "50")
  val (quickPicks, onQuickPicksChange) =
    rememberEnumPreference(QuickPicksKey, QuickPicks.QUICK_PICKS)
  val (showSpeedDial, onShowSpeedDialChange) = rememberPreference(ShowSpeedDialKey, true)
  val (randomizeHomeOrder, onRandomizeHomeOrderChange) =
    rememberPreference(RandomizeHomeOrderKey, false)

  StageSettingsGroup(title = stringResource(R.string.home_filters_curation)) {
    SegmentedSettingBlock(
      title = stringResource(R.string.recommendation_source),
      options =
        listOf(
          RecommendationSource.YOUTUBE to stringResource(R.string.recommendation_source_youtube),
          RecommendationSource.SPOTIFY to stringResource(R.string.recommendation_source_spotify),
        ),
      selected = recommendationSource,
      onSelect = { source ->
        if (source == RecommendationSource.SPOTIFY && spotifySpDc.isBlank()) {
          Toast.makeText(
              context,
              R.string.spotify_recommendation_login_required,
              Toast.LENGTH_LONG,
            )
            .show()
        } else {
          onRecommendationSourceChange(source)
        }
      },
    )
    SegmentedSettingBlock(
      title = stringResource(R.string.set_quick_picks),
      options =
        listOf(
          QuickPicks.QUICK_PICKS to stringResource(R.string.quick_picks),
          QuickPicks.LAST_LISTEN to stringResource(R.string.last_song_listened),
        ),
      selected = quickPicks,
      onSelect = onQuickPicksChange,
    )
    StageSettingsSliderRow(
      title = stringResource(R.string.top_length),
      valueText = stringResource(R.string.top_length_songs, lengthTop),
      value = (lengthTop.toFloatOrNull() ?: 50f).coerceIn(1f, 100f),
      valueRange = 1f..100f,
      onValueChange = { onLengthTopChange(it.roundToInt().toString()) },
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.explicit,
      title = stringResource(R.string.hide_explicit),
      subtitle = stringResource(R.string.hide_explicit_desc),
      checked = hideExplicit,
      onCheckedChange = onHideExplicitChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.slow_motion_video,
      title = stringResource(R.string.hide_video_songs),
      subtitle = stringResource(R.string.hide_video_songs_desc),
      checked = hideVideoSongs,
      onCheckedChange = onHideVideoSongsChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.hide_image,
      title = stringResource(R.string.hide_youtube_shorts),
      subtitle = stringResource(R.string.hide_youtube_shorts_desc),
      checked = hideYoutubeShorts,
      onCheckedChange = onHideYoutubeShortsChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.skip_next,
      title = stringResource(R.string.content_sponsor_block),
      subtitle = stringResource(R.string.content_sponsor_block_desc),
      checked = sponsorBlockEnabled,
      onCheckedChange = onSponsorBlockEnabledChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.grid_view,
      title = stringResource(R.string.speed_dial),
      subtitle = stringResource(R.string.speed_dial_desc_ui),
      checked = showSpeedDial,
      onCheckedChange = onShowSpeedDialChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.shuffle,
      title = stringResource(R.string.randomize_home_order),
      subtitle = stringResource(R.string.randomize_home_order_desc),
      checked = randomizeHomeOrder,
      onCheckedChange = onRandomizeHomeOrderChange,
    )
    StageSurfaceRow(
      onClick = { navController.navigate("blocked_artists") },
    ) {
      Icon(
        painter = rememberVectorPainter(Icons.Default.Block),
        contentDescription = null,
        tint = colors.accent,
        modifier = Modifier.size(20.dp),
      )
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = stringResource(R.string.blocked_artists),
          style = SonanceStageTokens.type.labelStrong,
          color = colors.inkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = stringResource(R.string.manage_hidden_artists_short),
          style = SonanceStageTokens.type.caption,
          color = colors.inkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Icon(
        painter = painterResource(R.drawable.navigate_next),
        contentDescription = null,
        tint = colors.inkMuted,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
private fun ArtistPageSection() {
  val (showArtistDescription, onShowArtistDescriptionChange) =
    rememberPreference(ShowArtistDescriptionKey, true)
  val (showArtistSubscriberCount, onShowArtistSubscriberCountChange) =
    rememberPreference(ShowArtistSubscriberCountKey, true)
  val (showMonthlyListeners, onShowMonthlyListenersChange) =
    rememberPreference(ShowMonthlyListenersKey, true)
  val (showArtistVideo, onShowArtistVideoChange) = rememberPreference(ShowArtistVideoKey, true)
  val (showArtistBackgroundVideo, onShowArtistBackgroundVideoChange) =
    rememberPreference(ShowArtistBackgroundVideoKey, true)

  StageSettingsGroup(title = stringResource(R.string.artist_page_section)) {
    StageSettingsToggleRow(
      iconRes = R.drawable.info,
      title = stringResource(R.string.artist_description_title),
      subtitle = stringResource(R.string.artist_description_desc),
      checked = showArtistDescription,
      onCheckedChange = onShowArtistDescriptionChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.account,
      title = stringResource(R.string.artist_subscriber_title),
      subtitle = stringResource(R.string.artist_subscriber_desc),
      checked = showArtistSubscriberCount,
      onCheckedChange = onShowArtistSubscriberCountChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.trending_up,
      title = stringResource(R.string.artist_monthly_listeners_title),
      subtitle = stringResource(R.string.artist_monthly_listeners_desc),
      checked = showMonthlyListeners,
      onCheckedChange = onShowMonthlyListenersChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.slow_motion_video,
      title = stringResource(R.string.artist_music_videos_title),
      subtitle = stringResource(R.string.artist_music_videos_desc),
      checked = showArtistVideo,
      onCheckedChange = onShowArtistVideoChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.slow_motion_video,
      title = stringResource(R.string.artist_bg_video_title),
      subtitle = stringResource(R.string.artist_bg_video_desc),
      checked = showArtistBackgroundVideo,
      onCheckedChange = onShowArtistBackgroundVideoChange,
    )
  }
}

@Composable
private fun LyricsRomanizationSection(onOpenProviderPriority: () -> Unit) {
  val (lyricsRomanizeJapanese, onLyricsRomanizeJapaneseChange) =
    rememberPreference(LyricsRomanizeJapaneseKey, true)
  val (lyricsRomanizeKorean, onLyricsRomanizeKoreanChange) =
    rememberPreference(LyricsRomanizeKoreanKey, true)
  val (lyricsRomanizeChinese, onLyricsRomanizeChineseChange) =
    rememberPreference(LyricsRomanizeChineseKey, true)
  val (_, onLyricsRomanizeHindiChange) = rememberPreference(LyricsRomanizeHindiKey, true)
  val (_, onLyricsRomanizePunjabiChange) = rememberPreference(LyricsRomanizePunjabiKey, true)
  val (lyricsRomanizeRussian, onLyricsRomanizeRussianChange) =
    rememberPreference(LyricsRomanizeRussianKey, true)
  val (_, onLyricsRomanizeUkrainianChange) = rememberPreference(LyricsRomanizeUkrainianKey, true)
  val (_, onLyricsRomanizeSerbianChange) = rememberPreference(LyricsRomanizeSerbianKey, true)
  val (_, onLyricsRomanizeBulgarianChange) = rememberPreference(LyricsRomanizeBulgarianKey, true)
  val (_, onLyricsRomanizeBelarusianChange) = rememberPreference(LyricsRomanizeBelarusianKey, true)
  val (_, onLyricsRomanizeKyrgyzChange) = rememberPreference(LyricsRomanizeKyrgyzKey, true)
  val (_, onLyricsRomanizeMacedonianChange) = rememberPreference(LyricsRomanizeMacedonianKey, true)
  val (lyricsRomanizeAsMain, onLyricsRomanizeAsMainChange) =
    rememberPreference(LyricsRomanizeAsMainKey, false)

  val romanizationSetters =
    listOf(
      onLyricsRomanizeJapaneseChange,
      onLyricsRomanizeKoreanChange,
      onLyricsRomanizeChineseChange,
      onLyricsRomanizeHindiChange,
      onLyricsRomanizePunjabiChange,
      onLyricsRomanizeRussianChange,
      onLyricsRomanizeUkrainianChange,
      onLyricsRomanizeSerbianChange,
      onLyricsRomanizeBulgarianChange,
      onLyricsRomanizeBelarusianChange,
      onLyricsRomanizeKyrgyzChange,
      onLyricsRomanizeMacedonianChange,
    )

  StageSettingsGroup(title = stringResource(R.string.lyrics_romanization_section)) {
    StageSettingsNavRow(
      iconRes = R.drawable.lyrics,
      title = stringResource(R.string.lyrics_provider_priority),
      subtitle = stringResource(R.string.lyrics_provider_priority_desc),
      onClick = onOpenProviderPriority,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.language_korean_latin,
      title = stringResource(R.string.lyrics_romanization),
      subtitle = stringResource(R.string.lyrics_romanization_desc),
      checked =
        lyricsRomanizeJapanese &&
          lyricsRomanizeKorean &&
          lyricsRomanizeChinese &&
          lyricsRomanizeRussian,
      onCheckedChange = { checked -> romanizationSetters.forEach { it(checked) } },
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.language_korean_latin,
      title = stringResource(R.string.lyrics_romanize_as_main),
      subtitle = stringResource(R.string.lyrics_romanize_as_main_desc),
      checked = lyricsRomanizeAsMain,
      onCheckedChange = onLyricsRomanizeAsMainChange,
    )
  }
}

@Composable
private fun NetworkStreamingSection(
  proxyEnabled: Boolean,
  onProxyEnabledChange: (Boolean) -> Unit,
  proxyUrl: String,
  onOpenProxyConfig: () -> Unit,
  onOpenPlaybackLogs: () -> Unit,
) {
  val (ipVersion, onIpVersionChange) = rememberEnumPreference(IpVersionKey, IpVersion.AUTO)
  val (enableCronet, onEnableCronetChange) = rememberPreference(EnableCronetKey, true)
  val (forceOpus, onForceOpusChange) = rememberPreference(ForceOpusKey, true)
  val (albumCanvasEnabled, onAlbumCanvasEnabledChange) =
    rememberPreference(AlbumCanvasEnabledKey, false)

  StageSettingsGroup(title = stringResource(R.string.network_diagnostics_section)) {
    SegmentedSettingBlock(
      title = stringResource(R.string.network_ip_version),
      options =
        listOf(
          IpVersion.AUTO to stringResource(R.string.ip_version_auto),
          IpVersion.IPV4 to stringResource(R.string.ip_version_ipv4),
          IpVersion.IPV6 to stringResource(R.string.ip_version_ipv6),
        ),
      selected = ipVersion,
      onSelect = onIpVersionChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.speed,
      title = stringResource(R.string.enable_cronet),
      subtitle = stringResource(R.string.cronet_desc_ui),
      checked = enableCronet,
      onCheckedChange = onEnableCronetChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.music_note,
      title = stringResource(R.string.force_opus),
      subtitle = stringResource(R.string.force_opus_desc_ui),
      checked = forceOpus,
      onCheckedChange = onForceOpusChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.slow_motion_video,
      title = stringResource(R.string.show_album_canvas),
      subtitle = stringResource(R.string.show_album_canvas_desc),
      checked = albumCanvasEnabled,
      onCheckedChange = onAlbumCanvasEnabledChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.wifi_proxy,
      title = stringResource(R.string.enable_proxy),
      subtitle = stringResource(R.string.enable_proxy_desc),
      checked = proxyEnabled,
      onCheckedChange = onProxyEnabledChange,
    )
    if (proxyEnabled) {
      StageSettingsNavRow(
        iconRes = R.drawable.settings,
        title = stringResource(R.string.config_proxy),
        subtitle = stringResource(R.string.config_proxy_desc),
        valueBadge =
          if (proxyUrl.isNotBlank() && proxyUrl != "host:port") proxyUrl
          else stringResource(R.string.configure_host),
        onClick = onOpenProxyConfig,
      )
    }
    StageSettingsNavRow(
      iconRes = R.drawable.info,
      title = stringResource(R.string.playback_diagnostic_logs),
      subtitle = stringResource(R.string.playback_diagnostic_logs_desc),
      onClick = onOpenPlaybackLogs,
    )
  }
}

@Composable
private fun <T> SegmentedSettingBlock(
  title: String,
  options: List<Pair<T, String>>,
  selected: T,
  onSelect: (T) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val optionMap = options.toMap()
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(SonanceStageTokens.shapes.row)
        .background(colors.sleeve)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.row)
        .padding(14.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = title,
      style = SonanceStageTokens.type.labelStrong,
      color = colors.inkPrimary,
    )
    StageSegmentedTabs(
      items = options.map { it.first },
      selectedItem = selected,
      onSelect = onSelect,
      labelProvider = { optionMap[it].orEmpty() },
      modifier = Modifier.fillMaxWidth(),
    )
  }
}
