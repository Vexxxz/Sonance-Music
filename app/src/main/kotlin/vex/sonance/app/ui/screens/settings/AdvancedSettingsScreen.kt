package vex.sonance.app.ui.screens.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import vex.sonance.app.R
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsNavRow
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.theme.SonanceStageTokens

private data class SettingsRouteEntry(
  val iconRes: Int,
  val titleRes: Int,
  val subtitleRes: Int,
  val route: String,
)

/** Settings hub for storage, content preferences, privacy, and app links. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedSettingsScreen(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
) {
  val context = LocalContext.current

  StageSettingsScaffold(
    kicker = "PENGATURAN SISTEM",
    title = stringResource(R.string.advanced_settings),
    subtitle = "Penyimpanan, filter konten, dan preferensi privasi.",
    navController = navController,
  ) {
    StorageAndContentSection(navController = navController)
    PrivacyAndAppSection(navController = navController, context = context)
  }
}

@Composable
private fun StorageAndContentSection(navController: NavController) {
  val entries =
    listOf(
      SettingsRouteEntry(
        R.drawable.storage,
        R.string.storage,
        R.string.setting_desc_storage,
        "settings/storage",
      ),
      SettingsRouteEntry(
        R.drawable.language,
        R.string.content,
        R.string.setting_desc_content,
        "settings/content",
      ),
      SettingsRouteEntry(
        R.drawable.security,
        R.string.blocked_artists,
        R.string.manage_hidden_artists,
        "blocked_artists",
      ),
    )

  StageSettingsGroup(
    title = stringResource(R.string.storage_and_content),
    badge = "${entries.size} MENU",
  ) {
    entries.forEachIndexed { index, entry ->
      StageSettingsNavRow(
        iconRes = entry.iconRes,
        title = stringResource(entry.titleRes),
        subtitle = stringResource(entry.subtitleRes),
        shape =
          if (index % 2 == 0) SonanceStageTokens.shapes.sleeve
          else SonanceStageTokens.shapes.sleeveMirror,
        onClick = { navController.navigate(entry.route) },
      )
    }
  }
}

@Composable
private fun PrivacyAndAppSection(
  navController: NavController,
  context: Context,
) {
  StageSettingsGroup(title = stringResource(R.string.privacy_and_app)) {
    StageSettingsNavRow(
      iconRes = R.drawable.security,
      title = stringResource(R.string.privacy),
      subtitle = stringResource(R.string.setting_desc_privacy),
      shape = SonanceStageTokens.shapes.sleeve,
      onClick = { navController.navigate("settings/privacy") },
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      StageSettingsNavRow(
        iconRes = R.drawable.link,
        title = stringResource(R.string.supported_links),
        subtitle = stringResource(R.string.supported_links_desc),
        shape = SonanceStageTokens.shapes.sleeveMirror,
        onClick = { openDefaultLinksSettings(context) },
      )
    }
  }
}

private fun openDefaultLinksSettings(context: Context) {
  runCatching {
    val intent =
      Intent(
          Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS,
          Uri.parse("package:${context.packageName}"),
        )
        .apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    context.startActivity(intent)
  }
    .onFailure {
      Toast.makeText(context, "Tidak dapat membuka pengaturan tautan", Toast.LENGTH_SHORT).show()
    }
}
