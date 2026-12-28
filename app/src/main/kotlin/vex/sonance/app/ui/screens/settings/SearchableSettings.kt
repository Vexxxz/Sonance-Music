package vex.sonance.app.ui.screens.settings

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import vex.sonance.app.BuildConfig
import vex.sonance.app.R

/** Represents a single entry surfaced by the Settings search bar. */
data class SearchableSetting(
  val title: String,
  val description: String?,
  val category: String,
  val route: String,
)

/** Returns the complete list of searchable settings across all settings sub-screens. */
@Composable
fun getAllSearchableSettings(): List<SearchableSetting> =
  buildPrimarySettings() +
    buildSupplementalSettings()
      .filterNot { it.route == "settings/ambient" }
      .distinctBy { it.title to it.route }

@Composable
private fun buildPrimarySettings(): List<SearchableSetting> = buildList {
  addEntry(R.string.about, R.string.about_desc, "About", "settings/about")
  addEntry(R.string.account, R.string.account_desc, "Account", "settings/account")
  addEntry(
    R.string.action_exported,
    R.string.action_exported_desc,
    "Appearance",
    "settings/appearance",
  )

  addAiTranslationEntries()
  addCoreEntriesAtoO()
  addPaletteEntries()
  addCoreEntriesPtoW()
  addAccountAndShortcutEntries()
  addProviderAndFeatureEntries()
  addLiquidGlassAndAmbientEntries()
  addAboutEntries()
}

@Composable
private fun MutableList<SearchableSetting>.addEntry(
  @StringRes titleRes: Int,
  @StringRes descRes: Int? = null,
  category: String,
  route: String,
) {
  add(
    SearchableSetting(
      title = stringResource(titleRes),
      description = descRes?.let { stringResource(it) },
      category = category,
      route = route,
    )
  )
}

@Composable
private fun MutableList<SearchableSetting>.addResourceBatch(
  category: String,
  route: String,
  vararg items: Pair<Int, Int?>,
) {
  items.forEach { (titleRes, descRes) ->
    addEntry(titleRes = titleRes, descRes = descRes, category = category, route = route)
  }
}

private fun MutableList<SearchableSetting>.addLiteralBatch(
  category: String,
  route: String,
  vararg items: Pair<String, String?>,
) {
  items.forEach { (title, description) ->
    add(
      SearchableSetting(
        title = title,
        description = description,
        category = category,
        route = route,
      )
    )
  }
}

@Composable
private fun MutableList<SearchableSetting>.addAiTranslationEntries() {
  addResourceBatch(
    category = "AI Lyrics Translation",
    route = "settings/ai",
    R.string.ai_api_key to R.string.ai_api_key_desc,
    R.string.ai_base_url to R.string.ai_base_url_desc,
    R.string.ai_deepl_formality to R.string.ai_deepl_formality_desc,
    R.string.ai_deepl_formality_default to R.string.ai_deepl_formality_default_desc,
    R.string.ai_deepl_formality_less to R.string.ai_deepl_formality_less_desc,
    R.string.ai_deepl_formality_more to R.string.ai_deepl_formality_more_desc,
    R.string.ai_lyrics_translation to R.string.ai_lyrics_translation_desc,
    R.string.ai_model to R.string.ai_model_desc,
    R.string.ai_provider to R.string.ai_provider_desc,
    R.string.ai_provider_claude_help to R.string.ai_provider_claude_help_desc,
    R.string.ai_provider_deepl_help to R.string.ai_provider_deepl_help_desc,
    R.string.ai_provider_gemini_help to R.string.ai_provider_gemini_help_desc,
    R.string.ai_provider_help to R.string.ai_provider_help_desc,
    R.string.ai_provider_mistral_help to R.string.ai_provider_mistral_help_desc,
    R.string.ai_provider_nvidia_help to R.string.ai_provider_nvidia_help_desc,
    R.string.ai_provider_openai_help to R.string.ai_provider_openai_help_desc,
    R.string.ai_provider_openrouter_help to R.string.ai_provider_openrouter_help_desc,
    R.string.ai_provider_opper_help to R.string.ai_provider_opper_help_desc,
    R.string.ai_provider_perplexity_help to R.string.ai_provider_perplexity_help_desc,
    R.string.ai_provider_requesty_help to R.string.ai_provider_requesty_help_desc,
    R.string.ai_provider_api_route_help to R.string.ai_provider_api_route_help_desc,
    R.string.ai_provider_xai_help to R.string.ai_provider_xai_help_desc,
    R.string.ai_setup_guide to R.string.ai_setup_guide_desc,
    R.string.ai_target_language to R.string.ai_target_language_desc,
    R.string.ai_translation_literal to R.string.ai_translation_literal_desc,
    R.string.ai_translation_mode to R.string.ai_translation_mode_desc,
    R.string.ai_translation_transcribed to R.string.ai_translation_transcribed_desc,
  )
}

@Composable
private fun MutableList<SearchableSetting>.addCoreEntriesAtoO() {
  addEntry(R.string.album_text, R.string.album_text_desc, "Content", "settings/content")
  add(
    SearchableSetting(
      "Dynamic Island",
      "Kapsul Liquid Glass melayang di atas aplikasi lain",
      "Appearance",
      "settings/appearance",
    )
  )
  addEntry(R.string.albums, R.string.albums_desc, "Appearance", "settings/appearance")
  addEntry(R.string.app_language, R.string.app_language_desc, "Content", "settings/content")
  addResourceBatch(
    category = "About",
    route = "settings/about",
    R.string.app_update_uptodate to R.string.app_update_uptodate_desc,
    R.string.app_updates_title to R.string.app_updates_title_desc,
  )
  addResourceBatch(
    category = "Appearance",
    route = "settings/appearance",
    R.string.appearance to R.string.appearance_desc,
    R.string.apple_music to R.string.apple_music_desc,
    R.string.apple_music_lyrics_blur to R.string.apple_music_lyrics_blur_desc,
    R.string.apple_music_style to R.string.apple_music_style_desc,
    R.string.apple_music_style_letter to R.string.apple_music_style_letter_desc,
  )
  addEntry(
    R.string.artist_page_settings,
    R.string.artist_page_settings_desc,
    "Content",
    "settings/content",
  )
  addEntry(R.string.artists, R.string.artists_desc, "Appearance", "settings/appearance")
  addResourceBatch(
    category = "Player and audio",
    route = "settings/player",
    R.string.audio_normalization to R.string.audio_normalization_desc,
    R.string.varispeed to R.string.varispeed_description,
    R.string.audio_offload to R.string.audio_offload_desc,
    R.string.audio_offload_disabled_by_crossfade to
      R.string.audio_offload_disabled_by_crossfade_desc,
    R.string.audio_quality to R.string.audio_quality_desc,
    R.string.auto_download_on_like to R.string.auto_download_on_like_desc,
    R.string.auto_load_more to R.string.auto_load_more_desc,
  )
  addEntry(
    R.string.auto_playlists,
    R.string.auto_playlists_desc,
    "Appearance",
    "settings/appearance",
  )
  addEntry(
    R.string.auto_skip_next_on_error,
    R.string.auto_skip_next_on_error_desc,
    "Player and audio",
    "settings/player",
  )
  addEntry(
    R.string.auto_update_check,
    R.string.auto_update_check_subtitle,
    "About",
    "settings/about",
  )
  addEntry(
    R.string.backup_restore,
    R.string.backup_restore_desc,
    "Backup & Restore",
    "settings/backup_restore",
  )
  addEntry(
    R.string.sonance_auto_backup_card_title,
    R.string.sonance_auto_backup_card_desc,
    "Sonance Account",
    "settings/backup_restore",
  )
  addEntry(R.string.big, R.string.big_desc, "Appearance", "settings/appearance")
  addResourceBatch(
    category = "Storage",
    route = "settings/storage",
    R.string.cache_size_warning_confirm to R.string.cache_size_warning_confirm_desc,
    R.string.cache_size_warning_message to R.string.cache_size_warning_message_desc,
    R.string.cache_size_warning_title to R.string.cache_size_warning_title_desc,
  )
  addResourceBatch(
    category = "Appearance",
    route = "settings/appearance",
    R.string.cd_back to R.string.cd_back_desc,
    R.string.cd_palette_item to R.string.cd_palette_item_desc,
    R.string.center to R.string.center_desc,
  )
  addEntry(
    R.string.clear_all_downloads,
    R.string.clear_all_downloads_desc,
    "Storage",
    "settings/storage",
  )
  addEntry(
    R.string.clear_downloaded_updates,
    R.string.clear_downloaded_updates_desc,
    "About",
    "settings/about",
  )
  addResourceBatch(
    category = "Storage",
    route = "settings/storage",
    R.string.clear_downloads_dialog to R.string.clear_downloads_dialog_desc,
    R.string.clear_image_cache to R.string.clear_image_cache_desc,
    R.string.clear_image_cache_dialog to R.string.clear_image_cache_dialog_desc,
  )
  addResourceBatch(
    category = "Privacy",
    route = "settings/privacy",
    R.string.clear_listen_history to R.string.clear_listen_history_desc,
    R.string.clear_listen_history_confirm to R.string.clear_listen_history_confirm_desc,
    R.string.clear_search_history to R.string.clear_search_history_desc,
    R.string.clear_search_history_confirm to R.string.clear_search_history_confirm_desc,
  )
  addResourceBatch(
    category = "Storage",
    route = "settings/storage",
    R.string.clear_song_cache to R.string.clear_song_cache_desc,
    R.string.clear_song_cache_dialog to R.string.clear_song_cache_dialog_desc,
  )
  addEntry(R.string.close, R.string.close_desc, "Content", "settings/content")
  addEntry(R.string.color_palette, R.string.color_palette_desc, "Appearance", "settings/appearance")
  addEntry(R.string.commits, R.string.commits_desc, "About", "settings/commits")
  addResourceBatch(
    category = "Content",
    route = "settings/content",
    R.string.config_proxy to R.string.config_proxy_desc,
    R.string.content to R.string.content_desc,
    R.string.content_country to R.string.content_country_desc,
    R.string.content_language to R.string.content_language_desc,
  )
  addEntry(
    R.string.crop_album_art,
    R.string.crop_album_art_desc,
    "Appearance",
    "settings/appearance",
  )
  addResourceBatch(
    category = "Player and audio",
    route = "settings/player",
    R.string.crossfade to R.string.crossfade_desc,
    R.string.crossfade_beta_message to R.string.crossfade_beta_message_desc,
    R.string.crossfade_beta_title to R.string.crossfade_beta_title_desc,
    R.string.crossfade_duration to R.string.crossfade_duration_desc,
    R.string.crossfade_gapless to R.string.crossfade_gapless_desc,
  )
  addResourceBatch(
    category = "Appearance",
    route = "settings/appearance",
    R.string.dark_theme_follow_system to R.string.dark_theme_follow_system_desc,
    R.string.default_ to R.string.default__desc,
    R.string.default_lib_chips to R.string.default_lib_chips_desc,
    R.string.default_open_tab to R.string.default_open_tab_desc,
    R.string.default_style to R.string.default_style_desc,
    R.string.density_restart_message to R.string.density_restart_message_desc,
  )
  addEntry(R.string.disable, R.string.disable_desc, "Storage", "settings/storage")
  addEntry(
    R.string.disable_load_more_when_repeat_all,
    R.string.disable_load_more_when_repeat_all_desc,
    "Player and audio",
    "settings/player",
  )
  addEntry(
    R.string.disable_screenshot,
    R.string.disable_screenshot_desc,
    "Privacy",
    "settings/privacy",
  )
  addEntry(
    R.string.display_density,
    R.string.display_density_desc,
    "Appearance",
    "settings/appearance",
  )
  addEntry(
    R.string.download_quality_title,
    R.string.download_quality_title_desc,
    "Player and audio",
    "settings/player",
  )
  addEntry(R.string.downloaded_songs, R.string.downloaded_songs_desc, "Storage", "settings/storage")
  addResourceBatch(
    category = "Appearance",
    route = "settings/appearance",
    R.string.lyrics_style_fluid to R.string.lyrics_style_fluid_desc,
    R.string.sonance_canvas to R.string.sonance_canvas_desc,
  )
  addEntry(R.string.enable, R.string.enable_desc, "Player and audio", "settings/player")
  addEntry(
    R.string.enable_authentication,
    R.string.enable_authentication_desc,
    "Content",
    "settings/content",
  )
  addResourceBatch(
    category = "Appearance",
    route = "settings/appearance",
    R.string.enable_dynamic_theme to R.string.enable_dynamic_theme_desc,
    R.string.enable_high_refresh_rate to R.string.enable_high_refresh_rate_desc,
  )
  addEntry(R.string.enable_proxy, R.string.enable_proxy_desc, "Content", "settings/content")
  addEntry(
    R.string.enable_similar_content,
    R.string.enable_similar_content_desc,
    "Player and audio",
    "settings/player",
  )
  addEntry(
    R.string.enable_swipe_thumbnail,
    R.string.enable_swipe_thumbnail_desc,
    "Appearance",
    "settings/appearance",
  )
  addEntry(R.string.enable_audio_export, R.string.enable_audio_export_desc, "Storage", "settings/storage")
  addEntry(R.string.export_directory, R.string.export_directory_desc, "Storage", "settings/storage")
  addResourceBatch(
    category = "Appearance",
    route = "settings/appearance",
    R.string.fade to R.string.fade_desc,
    R.string.filter_library to R.string.filter_library_desc,
    R.string.filter_local to R.string.filter_local_desc,
    R.string.follow_theme to R.string.follow_theme_desc,
  )
  addEntry(R.string.general, R.string.general_desc, "Romanization", "settings/appearance")
  addResourceBatch(
    category = "Appearance",
    route = "settings/appearance",
    R.string.glow to R.string.glow_desc,
    R.string.glow_animated to R.string.glow_animated_desc,
  )
  addEntry(R.string.google_cast, R.string.google_cast_desc, "Player and audio", "settings/player")
  addResourceBatch(
    category = "Appearance",
    route = "settings/appearance",
    R.string.gradient to R.string.gradient_desc,
    R.string.grid_cell_size to R.string.grid_cell_size_desc,
  )
  addEntry(R.string.hide_explicit, R.string.hide_explicit_desc, "Content", "settings/content")
  addResourceBatch(
    category = "Appearance",
    route = "settings/appearance",
    R.string.hide_player_thumbnail to R.string.hide_player_thumbnail_desc,
    R.string.hide_status_bar_on_fullscreen to R.string.hide_status_bar_on_fullscreen_desc,
  )
  addResourceBatch(
    category = "Content",
    route = "settings/content",
    R.string.hide_video_songs to R.string.hide_video_songs_desc,
    R.string.hide_youtube_shorts to R.string.hide_youtube_shorts_desc,
  )
  addEntry(
    R.string.history_duration,
    R.string.history_duration_desc,
    "Player and audio",
    "settings/player",
  )
  addEntry(R.string.home, R.string.home_desc, "Appearance", "settings/appearance")
  addEntry(R.string.image_cache, R.string.image_cache_desc, "Storage", "settings/storage")
  addResourceBatch(
    category = "Content",
    route = "settings/content",
    R.string.ip_version_auto to R.string.ip_version_auto_desc,
    R.string.ip_version_ipv4 to R.string.ip_version_ipv4_desc,
    R.string.ip_version_ipv6 to R.string.ip_version_ipv6_desc,
  )
  addEntry(R.string.karaoke, R.string.karaoke_desc, "Appearance", "settings/appearance")
  addEntry(
    R.string.keep_screen_on_when_player_is_expanded,
    R.string.keep_screen_on_when_player_is_expanded_desc,
    "Player and audio",
    "settings/player",
  )
  addEntry(
    R.string.last_song_listened,
    R.string.last_song_listened_desc,
    "Content",
    "settings/content",
  )
  addEntry(R.string.left, R.string.left_desc, "Appearance", "settings/appearance")
  add(
    SearchableSetting(
      stringResource(R.string.theme),
      "Choose app theme",
      "Theme",
      "settings/appearance/theme",
    )
  )
  addEntry(R.string.listen_history, R.string.listen_history_desc, "Privacy", "settings/privacy")
  addResourceBatch(
    category = "Appearance",
    route = "settings/appearance",
    R.string.listen_together_in_top_bar to R.string.listen_together_in_top_bar_desc,
    R.string.live_mesh to R.string.live_mesh_desc,
  )
  addResourceBatch(
    category = "Content",
    route = "settings/content",
    R.string.logs_heading to R.string.logs_heading_desc,
    R.string.lyrics to R.string.lyrics_desc,
  )
  addResourceBatch(
    category = "Appearance",
    route = "settings/appearance",
    R.string.lyrics_animation_metro to R.string.lyrics_animation_metro_desc,
    R.string.lyrics_animation_style to R.string.lyrics_animation_style_desc,
    R.string.lyrics_auto_scroll to R.string.lyrics_auto_scroll_desc,
    R.string.lyrics_click_change to R.string.lyrics_click_change_desc,
    R.string.lyrics_line_spacing to R.string.lyrics_line_spacing_desc,
  )
  addResourceBatch(
    category = "Content",
    route = "settings/content",
    R.string.lyrics_provider_priority to R.string.lyrics_provider_priority_desc,
    R.string.lyrics_romanization to R.string.lyrics_romanization_desc,
    R.string.lyrics_romanize_as_main to R.string.lyrics_romanize_as_main_desc,
  )
  addResourceBatch(
    category = "Appearance",
    route = "settings/appearance",
    R.string.lyrics_swipe_to_change_song to R.string.lyrics_swipe_to_change_song_desc,
    R.string.lyrics_text_position to R.string.lyrics_text_position_desc,
    R.string.lyrics_text_size to R.string.lyrics_text_size_desc,
    R.string.lyrics_thumbnail_play_pause to R.string.lyrics_thumbnail_play_pause_desc,
    R.string.lyrics_v2_fluid to R.string.lyrics_v2_fluid_desc,
  )
  addResourceBatch(
    category = "Storage",
    route = "settings/storage",
    R.string.max_image_cache_size to R.string.max_image_cache_size_desc,
    R.string.max_song_cache_size to R.string.max_song_cache_size_desc,
  )
  addResourceBatch(
    category = "Appearance",
    route = "settings/appearance",
    R.string.mini_player to R.string.mini_player_desc,
    R.string.miniplayer_background_style to R.string.miniplayer_background_style_desc,
  )
  addEntry(R.string.misc, R.string.misc_desc, "Privacy", "settings/privacy")
  addEntry(
    R.string.network_ip_version,
    R.string.network_ip_version_desc,
    "Content",
    "settings/content",
  )
  addEntry(R.string.none, R.string.none_desc, "Appearance", "settings/appearance")
  addEntry(R.string.not_set, R.string.not_set_desc, "Storage", "settings/storage")
}

@Composable
private fun MutableList<SearchableSetting>.addPaletteEntries() {
  addResourceBatch(
    category = "Appearance",
    route = "settings/appearance",
    R.string.palette_amber to R.string.palette_amber_desc,
    R.string.palette_blue to R.string.palette_blue_desc,
    R.string.palette_blue_grey to R.string.palette_blue_grey_desc,
    R.string.palette_brown to R.string.palette_brown_desc,
    R.string.palette_crimson to R.string.palette_crimson_desc,
    R.string.palette_cyan to R.string.palette_cyan_desc,
    R.string.palette_deep_orange to R.string.palette_deep_orange_desc,
    R.string.palette_deep_purple to R.string.palette_deep_purple_desc,
    R.string.palette_dynamic to R.string.palette_dynamic_desc,
    R.string.palette_green to R.string.palette_green_desc,
    R.string.palette_grey to R.string.palette_grey_desc,
    R.string.palette_indigo to R.string.palette_indigo_desc,
    R.string.palette_light_green to R.string.palette_light_green_desc,
    R.string.palette_lime to R.string.palette_lime_desc,
    R.string.palette_orange to R.string.palette_orange_desc,
    R.string.palette_purple to R.string.palette_purple_desc,
    R.string.palette_rose to R.string.palette_rose_desc,
    R.string.palette_sky_blue to R.string.palette_sky_blue_desc,
    R.string.palette_teal to R.string.palette_teal_desc,
    R.string.palette_yellow to R.string.palette_yellow_desc,
  )
}

@Composable
private fun MutableList<SearchableSetting>.addCoreEntriesPtoW() {
  addEntry(
    R.string.pause_listen_history,
    R.string.pause_listen_history_desc,
    "Privacy",
    "settings/privacy",
  )
  addEntry(
    R.string.pause_music_when_media_is_muted,
    R.string.pause_music_when_media_is_muted_desc,
    "Player and audio",
    "settings/player",
  )
  addEntry(
    R.string.pause_search_history,
    R.string.pause_search_history_desc,
    "Privacy",
    "settings/privacy",
  )
  addResourceBatch(
    category = "Player and audio",
    route = "settings/player",
    R.string.persistent_queue to R.string.persistent_queue_desc,
    R.string.persistent_shuffle_title to R.string.persistent_shuffle_title_desc,
  )
  addEntry(R.string.playback_logs, R.string.playback_logs_desc, "Content", "settings/content")
  addResourceBatch(
    category = "Player and audio",
    route = "settings/player",
    R.string.player to R.string.player_desc,
    R.string.player_and_audio to R.string.player_and_audio_desc,
  )
  add(SearchableSetting("Playback Engine", null, "Player and audio", "settings/player"))
  addResourceBatch(
    category = "Appearance",
    route = "settings/appearance",
    R.string.player_background_blur to R.string.player_background_blur_desc,
    R.string.player_background_style to R.string.player_background_style_desc,
    R.string.player_buttons_style to R.string.player_buttons_style_desc,
    R.string.player_slider_style to R.string.player_slider_style_desc,
    R.string.playlists to R.string.playlists_desc,
  )
  addEntry(
    R.string.prevent_duplicate_tracks_in_queue,
    R.string.prevent_duplicate_tracks_in_queue_desc,
    "Player and audio",
    "settings/player",
  )
  addEntry(
    R.string.primary_color_style,
    R.string.primary_color_style_desc,
    "Appearance",
    "settings/appearance",
  )
  addEntry(R.string.privacy, R.string.privacy_desc, "Privacy", "settings/privacy")
  addResourceBatch(
    category = "Content",
    route = "settings/content",
    R.string.proxy to R.string.proxy_desc,
    R.string.proxy_password to R.string.proxy_password_desc,
    R.string.proxy_type to R.string.proxy_type_desc,
    R.string.proxy_url to R.string.proxy_url_desc,
    R.string.proxy_username to R.string.proxy_username_desc,
  )
  addEntry(R.string.queue, R.string.queue_desc, "Player and audio", "settings/player")
  addResourceBatch(
    category = "Content",
    route = "settings/content",
    R.string.quick_picks to R.string.quick_picks_desc,
    R.string.randomize_home_order to R.string.randomize_home_order_desc,
  )
  addEntry(
    R.string.remember_shuffle_and_repeat,
    R.string.remember_shuffle_and_repeat_desc,
    "Player and audio",
    "settings/player",
  )
  addResourceBatch(
    category = "Appearance",
    route = "settings/appearance",
    R.string.reset to R.string.reset_desc,
    R.string.restart to R.string.restart_desc,
    R.string.restart_required to R.string.restart_required_desc,
  )
  addEntry(
    R.string.resume_on_bluetooth_connect,
    R.string.resume_on_bluetooth_connect_desc,
    "Player and audio",
    "settings/player",
  )
  addResourceBatch(
    category = "Appearance",
    route = "settings/appearance",
    R.string.right to R.string.right_desc,
    R.string.rotating_thumbnail to R.string.rotating_thumbnail_desc,
  )
  addEntry(R.string.save, R.string.save_desc, "Content", "settings/content")
  addEntry(R.string.search_history, R.string.search_history_desc, "Privacy", "settings/privacy")
  addEntry(
    R.string.seek_seconds_addup,
    R.string.seek_seconds_addup_desc,
    "Player and audio",
    "settings/player",
  )
  addEntry(
    R.string.sensitivity_percentage,
    R.string.sensitivity_percentage_desc,
    "Appearance",
    "settings/appearance",
  )
  addResourceBatch(
    category = "Content",
    route = "settings/content",
    R.string.set_quick_picks to R.string.set_quick_picks_desc,
    R.string.show_album_canvas to R.string.show_album_canvas_desc,
    R.string.show_artist_background_video to R.string.show_artist_background_video_desc,
    R.string.show_artist_monthly_listeners to R.string.show_artist_monthly_listeners_desc,
    R.string.show_artist_subscriber_count to R.string.show_artist_subscriber_count_desc,
    R.string.show_artist_video to R.string.show_artist_video_desc,
  )
  addResourceBatch(
    category = "Appearance",
    route = "settings/appearance",
    R.string.show_cached_playlist to R.string.show_cached_playlist_desc,
    R.string.show_comment_button to R.string.show_comment_button_desc,
    R.string.show_downloaded_playlist to R.string.show_downloaded_playlist_desc,
    R.string.show_liked_playlist to R.string.show_liked_playlist_desc,
    R.string.show_top_playlist to R.string.show_top_playlist_desc,
    R.string.show_uploaded_playlist to R.string.show_uploaded_playlist_desc,
  )
  addResourceBatch(
    category = "Player and audio",
    route = "settings/player",
    R.string.shuffle_playlist_first to R.string.shuffle_playlist_first_desc,
    R.string.skip_silence to R.string.skip_silence_desc,
    R.string.skip_silence_instant to R.string.skip_silence_instant_desc,
  )
  addResourceBatch(
    category = "Appearance",
    route = "settings/appearance",
    R.string.slide to R.string.slide_desc,
    R.string.slim to R.string.slim_desc,
    R.string.small to R.string.small_desc,
  )
  addEntry(R.string.song_cache, R.string.song_cache_desc, "Storage", "settings/storage")
  addResourceBatch(
    category = "Appearance",
    route = "settings/appearance",
    R.string.songs to R.string.songs_desc,
    R.string.squiggly to R.string.squiggly_desc,
    R.string.standard_lyrics_blur to R.string.standard_lyrics_blur_desc,
  )
  addEntry(
    R.string.stop_music_on_task_clear,
    R.string.stop_music_on_task_clear_desc,
    "Player and audio",
    "settings/player",
  )
  addEntry(R.string.storage, R.string.storage_desc, "Storage", "settings/storage")
  addResourceBatch(
    category = "Appearance",
    route = "settings/appearance",
    R.string.swipe_sensitivity to R.string.swipe_sensitivity_desc,
    R.string.swipe_song_to_add to R.string.swipe_song_to_add_desc,
    R.string.swipe_song_to_remove to R.string.swipe_song_to_remove_desc,
  )
  addEntry(R.string.system_default, R.string.system_default_desc, "Content", "settings/content")
  addResourceBatch(
    category = "Appearance",
    route = "settings/appearance",
    R.string.tertiary_color_style to R.string.tertiary_color_style_desc,
    R.string.theme to R.string.theme_desc,
    R.string.theme_colors to R.string.theme_colors_desc,
    R.string.theme_mode to R.string.theme_mode_desc,
    R.string.thumbnail_corner_radius to R.string.thumbnail_corner_radius_desc,
  )
  addEntry(R.string.top_length, R.string.top_length_desc, "Content", "settings/content")
  addEntry(R.string.unlimited, R.string.unlimited_desc, "Storage", "settings/storage")
  addResourceBatch(
    category = "About",
    route = "settings/about",
    R.string.update_available to R.string.update_available_desc,
    R.string.update_notifications to R.string.update_notifications_subtitle,
    R.string.update_settings_title to R.string.update_settings_title_desc,
    R.string.version to R.string.version_desc,
  )
  addEntry(R.string.view_commit_history, R.string.view_commit_history_desc, "About", "settings/commits")
  addResourceBatch(
    category = "Appearance",
    route = "settings/appearance",
    R.string.wavy to R.string.wavy_desc,
    R.string.wavy_play_pause to R.string.wavy_play_pause_desc,
  )
}

@Composable
private fun MutableList<SearchableSetting>.addAccountAndShortcutEntries() {
  addLiteralBatch(
    category = "Backup & Restore",
    route = "settings/backup_restore",
    "Import from local file" to null,
    "Import 'm3u' Playlist" to null,
    "Import 'csv' Playlist" to null,
    "Local Backup" to null,
  )
  add(SearchableSetting("Equalizer", null, "Player and audio", "settings/equalizer"))
  add(SearchableSetting("Integrations", null, "Account", "settings/integrations"))
  add(
    SearchableSetting(
      "Listen Together",
      null,
      "Integrations",
      "settings/integrations/listen_together",
    )
  )
  add(SearchableSetting("Apple Music Inspired", null, "Appearance", "settings/appearance"))
  add(
    SearchableSetting(
      stringResource(R.string.version, BuildConfig.VERSION_NAME),
      stringResource(R.string.version_desc),
      "About",
      "settings/about",
    )
  )
  addResourceBatch(
    category = "Account",
    route = "settings/account",
    R.string.discord_integration to R.string.discord_integration_desc,
    R.string.lastfm_integration to R.string.lastfm_integration_desc,
    R.string.listenbrainz_scrobbling to R.string.listenbrainz_scrobbling_desc,
    R.string.set_listenbrainz_token to R.string.set_listenbrainz_token_desc,
  )
}

@Composable
private fun MutableList<SearchableSetting>.addProviderAndFeatureEntries() {
  addLiteralBatch(
    category = "Player and audio",
    route = "settings/player",
    "Preload Next Song" to null,
    "Preload Limit" to null,
    "Preload Lyrics" to null,
  )
  addEntry(
    R.string.content_sponsor_block,
    R.string.content_sponsor_block_desc,
    "Content",
    "settings/content",
  )
  add(SearchableSetting("Speed Dial", null, "Content", "settings/content"))
  addEntry(R.string.service_uptime, R.string.service_uptime_desc, "Content", "settings/content")
  addLiteralBatch(
    category = "Appearance",
    route = "settings/appearance",
    "Hide volume slider" to null,
    "Show codec on player" to null,
  )
  addEntry(
    R.string.experiment_settings,
    R.string.experiment_settings_desc,
    "Discord",
    "settings/discord/experimental",
  )
  addLiteralBatch(
    category = "Discord",
    route = "settings/discord/experimental",
    "Show Button 1" to null,
    "Button 1 Label" to null,
    "Button 1 URL Source" to null,
    "Button 1 Custom URL" to null,
    "Show Button 2" to null,
    "Button 2 Label" to null,
    "Button 2 URL Source" to null,
    "Button 2 Custom URL" to null,
  )
  addResourceBatch(
    category = "Last.fm",
    route = "settings/lastfm",
    R.string.enable_scrobbling to R.string.enable_scrobbling_desc,
    R.string.lastfm_now_playing to R.string.lastfm_now_playing_desc,
    R.string.last_fm_send_likes to R.string.last_fm_send_likes_desc,
    R.string.scrobble_min_track_duration to R.string.scrobble_min_track_duration_desc,
    R.string.scrobble_delay_percent to R.string.scrobble_delay_percent_desc,
    R.string.scrobble_delay_minutes to R.string.scrobble_delay_minutes_desc,
  )
  add(SearchableSetting("Import", null, "Backup & Restore", "settings/backup_restore"))
  add(
    SearchableSetting(
      "DeepL ${stringResource(R.string.ai_api_key)}",
      stringResource(R.string.ai_api_key_desc),
      "AI Lyrics Translation",
      "settings/ai",
    )
  )
  addResourceBatch(
    category = "AI Lyrics Translation",
    route = "settings/ai",
    R.string.ai_auto_translate to R.string.ai_auto_translate_desc,
    R.string.ai_recommendations to R.string.ai_recommendations_desc,
    R.string.ai_recommendations_refresh to R.string.ai_recommendations_refresh_desc,
  )
  add(SearchableSetting("Supported Links", null, "Settings", "settings"))
  addResourceBatch(
    category = "Discord",
    route = "settings/discord",
    R.string.refresh to R.string.refresh_desc,
    R.string.discord_show_when_paused to R.string.discord_show_when_paused_desc,
    R.string.discord_activity_type to R.string.discord_activity_type_desc,
    R.string.large_image to R.string.large_image_desc,
    R.string.large_image_custom_url to R.string.large_image_custom_url_desc,
    R.string.small_image to R.string.small_image_desc,
    R.string.small_image_custom_url to R.string.small_image_custom_url_desc,
    R.string.logout_confirm_title to R.string.logout_confirm_title_desc,
  )
  add(SearchableSetting("Edit", null, "Discord", "settings/discord"))
  addResourceBatch(
    category = "Player and audio",
    route = "settings/player",
    R.string.automix to R.string.automix_desc,
    R.string.automix_debug to R.string.automix_debug_desc,
  )
  addResourceBatch(
    category = "Appearance",
    route = "settings/appearance/haptics",
    R.string.enable_haptics to R.string.enable_haptics_desc,
    R.string.haptics_intensity to R.string.haptics_intensity_desc,
    R.string.haptic_click_feedback to R.string.haptic_click_feedback_desc,
    R.string.haptic_long_press_feedback to R.string.haptic_long_press_feedback_desc,
    R.string.haptic_scroll_edge_feedback to R.string.haptic_scroll_edge_feedback_desc,
    R.string.haptic_slider_feedback to R.string.haptic_slider_feedback_desc,
  )
  addResourceBatch(
    category = "Listen Together",
    route = "settings/integrations/listen_together",
    R.string.listen_together_username to R.string.listen_together_username_desc,
    R.string.listen_together_create_room to R.string.listen_together_create_room_desc,
    R.string.listen_together_join_room to R.string.listen_together_join_room_desc,
    R.string.listen_together_blocked_users to R.string.listen_together_blocked_users_desc,
    R.string.listen_together_server_url to R.string.listen_together_server_url_desc,
    R.string.listen_together_auto_approval to R.string.listen_together_auto_approval_desc,
    R.string.listen_together_sync_volume to R.string.listen_together_sync_volume_desc,
    R.string.listen_together_smart_resync to R.string.listen_together_smart_resync_desc,
    R.string.listen_together_view_logs to R.string.listen_together_view_logs_desc,
    R.string.listen_together to R.string.listen_together_desc,
    R.string.listen_together_logs to R.string.listen_together_logs_desc,
    R.string.listen_together_choose_server to R.string.listen_together_choose_server_desc,
  )
  add(SearchableSetting("Data Saver Mode (Beta)", null, "Player and audio", "settings/player"))
  addResourceBatch(
    category = "Player and audio",
    route = "settings/player",
    R.string.audio_offload_description to null,
    R.string.export_desc to null,
    R.string.google_cast_description to null,
    R.string.persistent_shuffle_desc to null,
    R.string.seek_seconds_addup_description to null,
  )
  addEntry(R.string.show_artist_description, null, "Content", "settings/content")
  addEntry(R.string.show_comment_button_description, null, "Appearance", "settings/appearance")
  addEntry(R.string.similar_content_desc, null, "Player and audio", "settings/player")
}

@Composable
private fun MutableList<SearchableSetting>.addLiquidGlassAndAmbientEntries() {
  add(
    SearchableSetting(
      "Liquid Glass",
      "Real-time backdrop blur, lens refraction, and glass clarity controls",
      "Appearance",
      "settings/appearance/liquidglass",
    )
  )
  addResourceBatch(
    category = "Liquid Glass",
    route = "settings/appearance/liquidglass",
    R.string.liquid_glass_global_enabled to R.string.liquid_glass_global_enabled_desc,
    R.string.liquid_glass_vibrancy to R.string.liquid_glass_vibrancy_desc,
    R.string.liquid_glass_blur_radius to R.string.liquid_glass_blur_radius_desc,
    R.string.liquid_glass_lens_height to R.string.liquid_glass_lens_height_desc,
    R.string.liquid_glass_lens_amount to R.string.liquid_glass_lens_amount_desc,
    R.string.liquid_glass_chromatic_aberration to R.string.liquid_glass_chromatic_aberration_desc,
    R.string.liquid_glass_depth_effect to R.string.liquid_glass_depth_effect_desc,
    R.string.liquid_glass_surface_opacity to R.string.liquid_glass_surface_opacity_desc,
    R.string.liquid_glass_surface_tint to R.string.liquid_glass_surface_tint_desc,
    R.string.liquid_glass_text_color to R.string.liquid_glass_text_color_desc,
    R.string.liquid_glass_player to R.string.liquid_glass_player_desc,
    R.string.liquid_glass_mini_player to R.string.liquid_glass_mini_player_desc,
    R.string.liquid_glass_nav_bar to R.string.liquid_glass_nav_bar_desc,
  )
  add(
    SearchableSetting(
      "Ambient Mode",
      "Customize the appearance of the ambient player",
      "Appearance",
      "settings/appearance",
    )
  )
  addLiteralBatch(
    category = "Ambient Mode",
    route = "ambient_settings",
    "Music Art Size" to "Change the album art size in Ambient Mode",
    "Show Song Name" to "Display the current song title in Ambient Mode",
    "Show Artist Name" to "Display the current artist name in Ambient Mode",
    "Show Lyrics" to "Display synchronized lyrics if available in Ambient Mode",
  )
  addResourceBatch(
    category = "Player and audio",
    route = "settings/player",
    R.string.show_seek_buttons to R.string.show_seek_buttons_desc,
    R.string.download_on_wifi_only to R.string.download_on_wifi_only_desc,
    R.string.audio_loudness_preset to null,
    R.string.spatial_audio to R.string.spatial_audio_desc,
  )
  add(
    SearchableSetting(
      "Fetch faster lyrics",
      "Search for lyrics in parallel and choose the provider that responds first, ignoring priority",
      "Content",
      "settings/content",
    )
  )
  addEntry(R.string.discord, R.string.discord_integration_desc, "Account", "settings/account")
  add(SearchableSetting("Edit Discord Profile", null, "Discord", "settings/discord"))
  addEntry(R.string.preview, null, "Discord", "settings/discord")
  addEntry(R.string.not_logged_in, null, "LastFM", "settings/lastfm")
}

private fun MutableList<SearchableSetting>.addAboutEntries() {
  addLiteralBatch(
    category = "About",
    route = "settings/about",
    "Periksa Pembaruan" to "Cek pembaruan Sonance terbaru langsung dari Tentang",
  )
  add(
    SearchableSetting(
      "Catatan Rilis",
      "Lihat daftar pembaruan tiap versi",
      "About",
      "settings/changelog",
    )
  )
  addLiteralBatch(
    category = "About",
    route = "settings/about",
    "Website" to "Kunjungi situs resmi Sonance",
    "Discord" to "Gabung server komunitas Sonance",
    "GitHub Repository" to "Lihat kode sumber di GitHub",
    "Laporkan Bug" to "Kirim laporan bug atau saran fitur",
  )
  add(
    SearchableSetting(
      "Riwayat Commit",
      "Pantau perubahan kode terbaru",
      "About",
      "settings/commits",
    )
  )
  addLiteralBatch(
    category = "About",
    route = "settings/about",
    "Kredit EchoMusic" to "Basis proyek sumber terbuka EchoMusic dan fondasi open source",
    "Lisensi Sumber Terbuka" to "GNU General Public License v3.0",
  )
}

@Composable
private fun buildSupplementalSettings(): List<SearchableSetting> = buildList {
  addLiteralBatch(
    category = "Discord RPC",
    route = "settings/discord/experimental",
    "Show Button 1" to "Show Button 1 in Discord Rich Presence",
    "Button 1 Label" to "Label for Button 1",
    "Button 1 URL Source" to "URL Source for Button 1",
    "Button 1 Custom URL" to "Custom URL for Button 1",
    "Show Button 2" to "Show Button 2 in Discord Rich Presence",
    "Button 2 Label" to "Label for Button 2",
    "Button 2 URL Source" to "URL Source for Button 2",
    "Button 2 Custom URL" to "Custom URL for Button 2",
  )
  addLiteralBatch(
    category = "Backup and Restore",
    route = "settings/backup_restore",
    "Local Backup" to "Create a local backup",
    "Import" to "Import a local backup",
    "Import 'm3u' Playlist" to "Import an m3u playlist",
    "Import 'csv' Playlist" to "Import a csv playlist",
  )
  add(
    SearchableSetting(
      "Test Connection",
      "Test the connection to the AI provider",
      "AI Settings",
      "settings/ai",
    )
  )
  add(SearchableSetting("Blocked Artists", "Manage blocked artists", "Content", "settings/content"))
  add(SearchableSetting("Spotify", "Connect to Spotify", "Account", "settings/account"))
  add(SearchableSetting("Supported Links", "Manage supported links", "Settings", "settings"))
  addEntry(R.string.haptics, R.string.haptics_desc, "Appearance", "settings/appearance/haptics")
  addEntry(
    R.string.liquid_glass_settings,
    R.string.liquid_glass_settings_desc,
    "Appearance",
    "settings/appearance/liquidglass",
  )
  add(
    SearchableSetting(
      stringResource(R.string.app_font),
      "Choose the application font",
      "Appearance",
      "settings/appearance/font",
    )
  )
  addLiteralBatch(
    category = "Player and audio",
    route = "settings/player",
    "Data Saver Mode (Beta)" to "Low quality streaming for data saving",
    "Download with metadata" to "Downloads lyrics when downloading a song",
    "Playback Engine" to "Choose the playback engine",
    "Bit-Perfect USB-DAC Output" to "Direct UAC1/UAC2 driver bypassing Android OS mixer",
    "Preload Next Song" to "Cache the next song for gapless playback",
    "Preload Limit" to "Limit for preloaded songs",
    "Preload Lyrics" to "Also cache lyrics for the preloaded songs",
  )
  addLiteralBatch(
    category = "Appearance",
    route = "settings/ambient",
    "Show Music Art" to "Show album art in ambient mode",
    "Spacing Between Art and Lyrics" to "Adjust spacing between art and lyrics",
    "Lyrics Font Size" to "Adjust lyrics font size",
    "Lyrics Line Spacing" to "Adjust lyrics line spacing",
    "Lyrics Animation Style" to "Choose lyrics animation style",
    "Ambient Mode Settings" to "Configure ambient mode",
  )
  addLiteralBatch(
    category = "Extensions",
    route = "settings/extensions",
    "Prefer Extension Audio" to "Search extensions before YouTube Music",
    "High Quality (320kbps) Music Quality" to "Configure extension server endpoint in settings",
    "Add Custom Server" to "Add a custom extension server",
    "Add Extension" to "Add a new extension",
    "Extension Sources" to "Manage extension sources",
  )
  addLiteralBatch(
    category = "Content",
    route = "settings/content",
    "Blocked Artists" to "Manage blocked artists",
    "Force Opus Audio (itag 251)" to "Force high quality Opus audio",
    "Enable HTTP/3 (Cronet)" to "Enable experimental HTTP/3 support",
    "Suggestions Region" to "Select region for suggestions",
  )
  add(
    SearchableSetting(
      stringResource(R.string.recommendation_source),
      "Select the source for content recommendations",
      "Content",
      "settings/content",
    )
  )
  add(SearchableSetting("Speed Dial", "Configure speed dial", "Content", "settings/content"))
  addEntry(R.string.liquid_glass, R.string.liquid_glass_desc, "Appearance", "settings/appearance")
  addLiteralBatch(
    category = "Appearance",
    route = "settings/appearance",
    "Apple Music Inspired" to "Apple Music inspired UI",
    "Hide volume slider" to "Hide volume slider in player",
    "Show codec on player" to "Show audio codec information",
  )
}
