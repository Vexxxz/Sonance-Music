@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package vex.sonance.app.ui.screens.settings

import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.work.WorkInfo
import androidx.work.WorkManager
import coil3.compose.AsyncImage
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import vex.sonance.app.BuildConfig
import vex.sonance.app.R
import vex.sonance.app.constants.SonanceThemeKey
import vex.sonance.app.system.component.UpdateAvailableDialog
import vex.sonance.app.system.updater.ChangelogSection
import vex.sonance.app.system.updater.UPDATE_DOWNLOAD_WORK_NAME
import vex.sonance.app.system.updater.cancelUpdateDownload
import vex.sonance.app.system.updater.checkForUpdate
import vex.sonance.app.system.updater.clearDownloadedApks
import vex.sonance.app.system.updater.enqueueUpdateDownload
import vex.sonance.app.system.updater.formatByteProgress
import vex.sonance.app.system.updater.getAutoUpdateCheckSetting
import vex.sonance.app.system.updater.getUpdateNotificationsSetting
import vex.sonance.app.system.updater.launchApkInstaller
import vex.sonance.app.system.updater.progressToPercent
import vex.sonance.app.system.updater.resolveExactProgress
import vex.sonance.app.system.updater.resolvePendingUpdateApkSuspend
import vex.sonance.app.system.updater.saveAutoUpdateCheckSetting
import vex.sonance.app.system.updater.saveUpdateNotificationsSetting
import vex.sonance.app.ui.component.AnimatedDownloadProgressBar
import vex.sonance.app.ui.component.SonanceCard
import vex.sonance.app.ui.component.SonanceDivider
import vex.sonance.app.ui.component.SonanceNavRow
import vex.sonance.app.ui.component.SonanceSectionHeader
import vex.sonance.app.ui.component.SonanceSettingsScaffold
import vex.sonance.app.ui.component.SonanceToggleRow
import vex.sonance.app.ui.component.reactiveTouchLoop
import vex.sonance.app.ui.theme.LocalSonancePalette
import vex.sonance.app.ui.theme.SonanceThemeId
import vex.sonance.app.utils.IconUtils
import vex.sonance.app.utils.rememberPreference

private const val GITHUB_CONTRIBUTORS_API =
  "https://api.github.com/repos/Vexxxz/Sonance/contributors"
private const val ECHOMUSIC_REPO_URL = "https://github.com/EchoMusicApp/Echo-Music"
private const val GPL3_LICENSE_URL = "https://www.gnu.org/licenses/gpl-3.0.html"
private const val TAKO_DONATE_URL = "https://tako.id/Vexxx"
private const val TRAKTEER_DONATE_URL = "https://trakteer.id/Vexxxx"

private data class AboutContributor(
  val login: String,
  val avatarUrl: String,
  val htmlUrl: String,
)

private val PRIMARY_MAINTAINER =
  AboutContributor("Vexxxz", "https://github.com/Vexxxz.png", "https://github.com/Vexxxz")

/**
 * About screen showing telemetry, inline update checker, community links, contributors, and
 * GPL/EchoMusic credits.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  onBack: (() -> Unit)? = null,
  highlightKey: String? = null,
) {
  val uriHandler = LocalUriHandler.current
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  val sonanceThemeStr by rememberPreference(SonanceThemeKey, SonanceThemeId.OBSIDIAN.name)
  val activeThemeId = remember(sonanceThemeStr) { SonanceThemeId.fromString(sonanceThemeStr) }
  val activeIcon = remember(activeThemeId) { IconUtils.iconForTheme(activeThemeId) }

  var isCheckingUpdate by remember { mutableStateOf(false) }
  var updateCheckedOnce by remember { mutableStateOf(false) }
  var updateAvailable by remember { mutableStateOf(false) }
  var updateTag by remember { mutableStateOf("") }
  var updateSize by remember { mutableStateOf("") }
  var updateDesc by remember { mutableStateOf<String?>(null) }
  var updateChangelog by remember { mutableStateOf<List<ChangelogSection>>(emptyList()) }
  var updateApkUrl by remember { mutableStateOf<String?>(null) }
  var updateStatusMessage by remember { mutableStateOf<String?>(null) }
  var updateIsError by remember { mutableStateOf(false) }
  var showUpdateDialog by remember { mutableStateOf(false) }

  var isDownloading by remember { mutableStateOf(false) }
  var downloadProgress by remember { mutableFloatStateOf(0f) }
  var downloadedBytes by remember { mutableLongStateOf(0L) }
  var totalBytes by remember { mutableLongStateOf(-1L) }
  var downloadedFile by remember { mutableStateOf<File?>(null) }
  var autoUpdateEnabled by remember { mutableStateOf(getAutoUpdateCheckSetting(context)) }
  var updateNotificationsEnabled by remember {
    mutableStateOf(getUpdateNotificationsSetting(context))
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner, context) {
    val lifecycleObserver = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME && !isDownloading) {
        scope.launch {
          val pending = resolvePendingUpdateApkSuspend(context, downloadedFile?.absolutePath)
          if (pending == null && downloadedFile != null) {
            downloadedFile = null
            downloadProgress = 0f
            updateAvailable = false
            updateStatusMessage = null
          }
        }
      }
    }
    lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
    onDispose { lifecycleOwner.lifecycle.removeObserver(lifecycleObserver) }
  }

  DisposableEffect(context) {
    val liveData =
      WorkManager.getInstance(context).getWorkInfosForUniqueWorkLiveData(UPDATE_DOWNLOAD_WORK_NAME)
    val observer =
      Observer<List<WorkInfo>> { workInfos ->
        val workInfo = workInfos.firstOrNull() ?: return@Observer
        when (workInfo.state) {
          WorkInfo.State.ENQUEUED,
          WorkInfo.State.BLOCKED,
          WorkInfo.State.RUNNING -> {
            isDownloading = true
            downloadProgress = workInfo.progress.getFloat("progress", -1f)
            downloadedBytes = workInfo.progress.getLong("downloaded_bytes", 0L)
            totalBytes = workInfo.progress.getLong("total_bytes", -1L)
          }
          WorkInfo.State.SUCCEEDED -> {
            isDownloading = false
            downloadedBytes = 0L
            totalBytes = -1L
            val filePath = workInfo.outputData.getString("file_path")
            scope.launch {
              val pending = resolvePendingUpdateApkSuspend(context, filePath)
              if (pending != null) {
                downloadedFile = pending
                downloadProgress = 1f
              } else {
                downloadedFile = null
                downloadProgress = 0f
                if (updateAvailable && !updateCheckedOnce) {
                  updateAvailable = false
                  updateStatusMessage = null
                }
              }
            }
          }
          WorkInfo.State.FAILED -> {
            isDownloading = false
            downloadProgress = 0f
            downloadedBytes = 0L
            totalBytes = -1L
            Toast.makeText(context, context.getString(R.string.download_failed), Toast.LENGTH_SHORT).show()
          }
          WorkInfo.State.CANCELLED -> {
            isDownloading = false
            downloadProgress = 0f
            downloadedBytes = 0L
            totalBytes = -1L
          }
        }
      }
    liveData.observeForever(observer)
    onDispose { liveData.removeObserver(observer) }
  }

  val startOrInstallUpdate: () -> Unit = {
    val readyFile = downloadedFile?.takeIf(File::exists)
    if (readyFile != null) {
      launchApkInstaller(context, readyFile)
    } else {
      val url = updateApkUrl
      if (!url.isNullOrBlank()) {
        downloadedFile = null
        downloadProgress = 0f
        isDownloading = true
        enqueueUpdateDownload(context, url, updateTag, updateSize)
      } else {
        Toast.makeText(context, context.getString(R.string.download_failed), Toast.LENGTH_SHORT).show()
      }
    }
  }

  var contributors by remember { mutableStateOf(listOf(PRIMARY_MAINTAINER)) }
  LaunchedEffect(Unit) { contributors = fetchGithubContributors() }

  val triggerInlineUpdateCheck = {
    if (!isCheckingUpdate) {
      isCheckingUpdate = true
      updateIsError = false
      updateStatusMessage = null
      scope.launch {
        checkForUpdate(
          context = context,
          onSuccess = { tag, isAvailable, changelog, size, _, description, _, apkUrl ->
            isCheckingUpdate = false
            updateCheckedOnce = true
            if (isAvailable && apkUrl != null) {
              updateAvailable = true
              updateTag = tag
              updateSize = size
              updateDesc = description
              updateChangelog = changelog
              updateApkUrl = apkUrl
              updateStatusMessage =
                "Versi $tag tersedia${if (size.isNotBlank()) " • $size MB" else ""}"
              showUpdateDialog = true
            } else {
              updateAvailable = false
              updateApkUrl = null
              downloadedFile = null
              downloadProgress = 0f
              scope.launch(Dispatchers.IO) { clearDownloadedApks(context) }
              updateStatusMessage = "Sonance sudah versi terbaru (v${BuildConfig.VERSION_NAME})"
            }
          },
          onError = {
            isCheckingUpdate = false
            updateCheckedOnce = true
            updateIsError = true
            updateStatusMessage = "Gagal terhubung ke server pembaruan"
          },
        )
      }
    }
  }

  if (showUpdateDialog && updateAvailable) {
    UpdateAvailableDialog(
      version = updateTag,
      changelog = updateChangelog,
      description = updateDesc,
      onDismiss = { showUpdateDialog = false },
      onUpdate = {
        showUpdateDialog = false
        startOrInstallUpdate()
      },
    )
  }

  val highlightLower = highlightKey?.lowercase().orEmpty()

  SonanceSettingsScaffold(
    title = stringResource(R.string.about),
    navController = navController,
    scrollBehavior = scrollBehavior,
  ) {
    StudioTelemetryHeroCard(
      appName = stringResource(R.string.app_name),
      themeDisplayName = activeThemeId.displayName,
      iconRes = activeIcon.previewRes,
      isCheckingUpdate = isCheckingUpdate,
      updateCheckedOnce = updateCheckedOnce,
      updateAvailable = updateAvailable,
      updateTag = updateTag,
      updateStatusMessage = updateStatusMessage,
      updateIsError = updateIsError,
      isDownloading = isDownloading,
      downloadProgress = downloadProgress,
      downloadedBytes = downloadedBytes,
      totalBytes = totalBytes,
      hasDownloadedUpdate = downloadedFile?.exists() == true,
      autoUpdateEnabled = autoUpdateEnabled,
      updateNotificationsEnabled = updateNotificationsEnabled,
      isHighlighted = highlightLower.contains("pembaruan") || highlightLower.contains("update"),
      initiallyExpandedPrefs =
        highlightLower.contains("otomatis") ||
          highlightLower.contains("auto") ||
          highlightLower.contains("notifikasi") ||
          highlightLower.contains("notification"),
      onCheckUpdate = triggerInlineUpdateCheck,
      onOpenUpdateDetail = {
        when {
          downloadedFile?.exists() == true -> launchApkInstaller(context, downloadedFile!!)
          updateAvailable -> showUpdateDialog = true
          else -> triggerInlineUpdateCheck()
        }
      },
      onDownloadOrInstall = startOrInstallUpdate,
      onCancelDownload = { cancelUpdateDownload(context) },
      onOpenChangelog = { navController.navigate("settings/changelog") },
      onToggleAutoUpdate = { enabled ->
        autoUpdateEnabled = enabled
        saveAutoUpdateCheckSetting(context, enabled)
      },
      onToggleUpdateNotifications = { enabled ->
        updateNotificationsEnabled = enabled
        saveUpdateNotificationsSetting(context, enabled)
      },
    )

    AboutCommunitySection(highlightLower = highlightLower, onOpenUri = uriHandler::openUri)

    AboutSourceAndIssuesSection(
      highlightLower = highlightLower,
      onOpenUri = uriHandler::openUri,
      onOpenCommits = { navController.navigate("settings/commits") },
    )

    if (contributors.isNotEmpty()) {
      AboutContributorsSection(contributors = contributors, onOpenUri = uriHandler::openUri)
    }

    AboutCreditsSection(onOpenUri = uriHandler::openUri)

    AboutLicensesSection(
      isHighlighted = highlightLower.contains("lisensi") || highlightLower.contains("license"),
      onOpenLicense = { uriHandler.openUri(GPL3_LICENSE_URL) },
    )

    AboutBuildFooter()
  }
}

@Composable
private fun AboutCommunitySection(
  highlightLower: String,
  onOpenUri: (String) -> Unit,
) {
  SonanceSectionHeader(stringResource(R.string.about_dev_community))
  BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
    val isWideLayout = maxWidth >= 560.dp
    if (isWideLayout) {
      Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        CreatorSignatureCard(
          onClick = { onOpenUri("https://github.com/Vexxxz") },
          modifier = Modifier.weight(1.75f).fillMaxHeight().heightIn(min = 216.dp),
        )
        Column(
          modifier = Modifier.weight(1f).fillMaxHeight(),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          CommunityBentoTile(
            icon = painterResource(R.drawable.ic_discord_new),
            title = "Discord",
            subtitle = stringResource(R.string.discord_community_subtitle),
            accentIcon = true,
            isHighlighted = highlightLower.contains("discord"),
            onClick = { onOpenUri("https://discord.gg/DgYqpHJtwy") },
            modifier = Modifier.fillMaxWidth().weight(1f),
          )
          CommunityBentoTile(
            icon = painterResource(R.drawable.website),
            title = "Website",
            subtitle = "sonance-web",
            accentIcon = false,
            isHighlighted = highlightLower.contains("website"),
            onClick = { onOpenUri("https://sonance-web.vercel.app") },
            modifier = Modifier.fillMaxWidth().weight(1f),
          )
        }
      }
    } else {
      val heroHeight = (maxWidth * 9f / 16f).coerceIn(192.dp, 260.dp)
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        CreatorSignatureCard(
          onClick = { onOpenUri("https://github.com/Vexxxz") },
          modifier = Modifier.fillMaxWidth().height(heroHeight),
        )
        Row(
          modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          CommunityBentoTile(
            icon = painterResource(R.drawable.ic_discord_new),
            title = "Discord",
            subtitle = stringResource(R.string.discord_community_subtitle),
            accentIcon = true,
            isHighlighted = highlightLower.contains("discord"),
            onClick = { onOpenUri("https://discord.gg/DgYqpHJtwy") },
            modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 100.dp),
          )
          CommunityBentoTile(
            icon = painterResource(R.drawable.website),
            title = "Website",
            subtitle = "sonance-web",
            accentIcon = false,
            isHighlighted = highlightLower.contains("website"),
            onClick = { onOpenUri("https://sonance-web.vercel.app") },
            modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 100.dp),
          )
        }
      }
    }
  }

  Row(
    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    CommunityBentoTile(
      icon = painterResource(R.drawable.ic_tako),
      title = "Tako",
      subtitle = "Dukung kreator",
      accentIcon = true,
      isHighlighted = highlightLower.contains("tako") || highlightLower.contains("donas"),
      onClick = { onOpenUri(TAKO_DONATE_URL) },
      modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 96.dp),
    )
    CommunityBentoTile(
      icon = painterResource(R.drawable.ic_trakteer),
      title = "Trakteer",
      subtitle = "Traktir kopi",
      accentIcon = true,
      isHighlighted = highlightLower.contains("trakteer") || highlightLower.contains("donas"),
      onClick = { onOpenUri(TRAKTEER_DONATE_URL) },
      modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 96.dp),
    )
  }
}

@Composable
private fun AboutSourceAndIssuesSection(
  highlightLower: String,
  onOpenUri: (String) -> Unit,
  onOpenCommits: () -> Unit,
) {
  SonanceSectionHeader(stringResource(R.string.source_code_and_issues))
  Row(
    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    CommunityBentoTile(
      icon = painterResource(R.drawable.github),
      title = stringResource(R.string.github_repo),
      subtitle = "Vexxxz/Sonance",
      accentIcon = false,
      isHighlighted = highlightLower.contains("github"),
      onClick = { onOpenUri("https://github.com/Vexxxz/Sonance") },
      modifier = Modifier.weight(1f).fillMaxHeight(),
    )
    CommunityBentoTile(
      icon = painterResource(R.drawable.bug_report),
      title = stringResource(R.string.report_bug),
      subtitle = stringResource(R.string.report_bug_desc),
      accentIcon = true,
      isHighlighted = highlightLower.contains("bug"),
      onClick = { onOpenUri("https://github.com/Vexxxz/Sonance/issues") },
      modifier = Modifier.weight(1f).fillMaxHeight(),
    )
  }

  SonanceCard {
    SonanceNavRow(
      icon = painterResource(R.drawable.commit),
      title = stringResource(R.string.commit_history),
      subtitle = stringResource(R.string.commit_history_desc),
      isHighlighted = highlightLower.contains("commit"),
      onClick = onOpenCommits,
    )
  }
}

@Composable
private fun AboutContributorsSection(
  contributors: List<AboutContributor>,
  onOpenUri: (String) -> Unit,
) {
  val palette = LocalSonancePalette.current

  SonanceSectionHeader(stringResource(R.string.project_contributors))
  SonanceCard {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 14.dp, vertical = 14.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      contributors.forEachIndexed { index, contributor ->
        val isMaintainer = index == 0
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = palette.surface,
          border =
            BorderStroke(
              1.dp,
              if (isMaintainer) palette.accent.copy(alpha = 0.45f) else palette.border,
            ),
          modifier =
            Modifier.reactiveTouchLoop(pressScale = 0.96f)
              .clip(RoundedCornerShape(14.dp))
              .clickable { onOpenUri(contributor.htmlUrl) },
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            AsyncImage(
              model = contributor.avatarUrl,
              contentDescription = contributor.login,
              contentScale = ContentScale.Crop,
              modifier =
                Modifier.size(32.dp)
                  .clip(CircleShape)
                  .border(
                    1.dp,
                    if (isMaintainer) palette.accent else palette.borderHighlight,
                    CircleShape,
                  ),
            )
            Column {
              Text(
                text = contributor.login,
                style =
                  MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp,
                  ),
                color = palette.textHigh,
                maxLines = 1,
              )
              Text(
                text =
                  stringResource(
                    if (isMaintainer) R.string.contributor_maintainer else R.string.contributor_role
                  ),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = if (isMaintainer) palette.accent else palette.textLow,
                maxLines = 1,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AboutCreditsSection(onOpenUri: (String) -> Unit) {
  val palette = LocalSonancePalette.current

  SonanceSectionHeader(stringResource(R.string.credits_title))
  SonanceCard {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .reactiveTouchLoop(pressScale = 0.985f)
          .clickable { onOpenUri(ECHOMUSIC_REPO_URL) }
          .padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier =
          Modifier.size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(palette.accent.copy(alpha = 0.14f))
            .border(0.8.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          painter = painterResource(R.drawable.github),
          contentDescription = null,
          tint = palette.accent,
          modifier = Modifier.size(20.dp),
        )
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = stringResource(R.string.based_on_echomusic),
          style =
            MaterialTheme.typography.titleSmall.copy(
              fontWeight = FontWeight.Bold,
              fontSize = 14.5.sp,
            ),
          color = palette.textHigh,
        )
        Text(
          text = stringResource(R.string.based_on_echomusic_desc),
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
          color = palette.textMedium,
        )
      }
      Text(text = "↗", style = MaterialTheme.typography.labelLarge, color = palette.textLow)
    }
  }
}

@Composable
private fun AboutLicensesSection(isHighlighted: Boolean, onOpenLicense: () -> Unit) {
  SonanceSectionHeader(stringResource(R.string.licenses_title))
  SonanceCard {
    SonanceNavRow(
      icon = painterResource(R.drawable.info),
      title = stringResource(R.string.open_source_license),
      subtitle = "GNU General Public License v3.0",
      isHighlighted = isHighlighted,
      onClick = onOpenLicense,
    )
  }
}

@Composable
private fun AboutBuildFooter() {
  val palette = LocalSonancePalette.current
  Spacer(Modifier.height(4.dp))
  Text(
    text =
      "${BuildConfig.APPLICATION_ID}  •  Build ${BuildConfig.VERSION_CODE}  •  Open Source Audio",
    style =
      MaterialTheme.typography.labelSmall.copy(
        fontFamily = FontFamily.Monospace,
        fontSize = 10.5.sp,
      ),
    color = palette.textLow,
    textAlign = TextAlign.Center,
    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
  )
}

@Composable
private fun StudioTelemetryHeroCard(
  appName: String,
  themeDisplayName: String,
  iconRes: Int,
  isCheckingUpdate: Boolean,
  updateCheckedOnce: Boolean,
  updateAvailable: Boolean,
  updateTag: String,
  updateStatusMessage: String?,
  updateIsError: Boolean,
  isDownloading: Boolean,
  downloadProgress: Float,
  downloadedBytes: Long,
  totalBytes: Long,
  hasDownloadedUpdate: Boolean,
  autoUpdateEnabled: Boolean,
  updateNotificationsEnabled: Boolean,
  isHighlighted: Boolean,
  initiallyExpandedPrefs: Boolean,
  onCheckUpdate: () -> Unit,
  onOpenUpdateDetail: () -> Unit,
  onDownloadOrInstall: () -> Unit,
  onCancelDownload: () -> Unit,
  onOpenChangelog: () -> Unit,
  onToggleAutoUpdate: (Boolean) -> Unit,
  onToggleUpdateNotifications: (Boolean) -> Unit,
) {
  val palette = LocalSonancePalette.current
  var prefsExpanded by remember(initiallyExpandedPrefs) { mutableStateOf(initiallyExpandedPrefs) }
  val chevronRotation by
    animateFloatAsState(
      targetValue = if (prefsExpanded) 180f else 0f,
      animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
      label = "update_prefs_chevron",
    )
  val infiniteTransition = rememberInfiniteTransition(label = "studio_telemetry")
  val wavePhase by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = (2f * PI).toFloat(),
      animationSpec =
        infiniteRepeatable(
          animation =
            tween(
              durationMillis = if (isCheckingUpdate || isDownloading) 2000 else 4800,
              easing = LinearEasing,
            ),
          repeatMode = RepeatMode.Restart,
        ),
      label = "wave_phase",
    )
  val pulseAlpha by
    infiniteTransition.animateFloat(
      initialValue = 0.35f,
      targetValue = 1.0f,
      animationSpec =
        infiniteRepeatable(
          animation =
            tween(
              durationMillis = if (isCheckingUpdate || isDownloading) 700 else 1600,
              easing = FastOutSlowInEasing,
            ),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "pulse_alpha",
    )
  val scanSweep by
    infiniteTransition.animateFloat(
      initialValue = -0.2f,
      targetValue = 1.2f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1500, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "scan_sweep",
    )
  val exactProgress = resolveExactProgress(downloadProgress, downloadedBytes, totalBytes)
  val animatedProgress by
    animateFloatAsState(
      targetValue = exactProgress.coerceIn(0f, 1f),
      animationSpec = tween(durationMillis = 110, easing = LinearEasing),
      label = "hero_download_progress",
    )

  val archLabel = remember {
    if (BuildConfig.DEBUG) "DEBUG" else BuildConfig.ARCHITECTURE.uppercase()
  }

  val byteProgressText =
    remember(downloadedBytes, totalBytes) { formatByteProgress(downloadedBytes, totalBytes) }
  val statusBannerText =
    when {
      hasDownloadedUpdate ->
        if (updateTag.isNotBlank()) "Sonance $updateTag siap dipasang"
        else stringResource(R.string.update_ready)
      isDownloading -> {
        listOfNotNull(
          if (exactProgress >= 0f)
            stringResource(R.string.downloading_percent, progressToPercent(exactProgress))
          else stringResource(R.string.downloading_update),
          byteProgressText.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
      }
      isCheckingUpdate -> "Memeriksa rilis terbaru…"
      else -> updateStatusMessage
    }

  val activeHaloColor =
    if (hasDownloadedUpdate) Color(0xFF22C55E) else palette.accent

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(22.dp),
    color = palette.card,
    border =
      BorderStroke(
        width = if (isHighlighted || updateAvailable || isDownloading || hasDownloadedUpdate) 1.3.dp else 1.dp,
        color =
          if (isHighlighted || updateAvailable || isDownloading || hasDownloadedUpdate)
            activeHaloColor.copy(alpha = 0.7f)
          else palette.borderHighlight.copy(alpha = 0.65f),
      ),
  ) {
    Box(modifier = Modifier.fillMaxWidth()) {
      StudioTelemetryBackdropCanvas(
        wavePhase = wavePhase,
        accentColor = activeHaloColor,
        isBusy = isCheckingUpdate || isDownloading,
        isDownloading = isDownloading,
        downloadProgress = if (exactProgress >= 0f) animatedProgress else -1f,
        scanSweep = scanSweep,
      )

      Column(
        modifier = Modifier.fillMaxWidth().padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        StudioTelemetryHeader(
          appName = appName,
          iconRes = iconRes,
          accentColor = activeHaloColor,
        )

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          TelemetryBadge(text = "v${BuildConfig.VERSION_NAME} STABLE", highlighted = true)
          TelemetryBadge(text = archLabel)
          TelemetryBadge(text = "API ${Build.VERSION.SDK_INT}")
          TelemetryBadge(text = themeDisplayName)
        }

        SonanceDivider()

        StudioUpdateConsoleBanner(
          updateStatusMessage = statusBannerText,
          updateAvailable = updateAvailable || hasDownloadedUpdate || isDownloading,
          updateIsError = updateIsError && !isDownloading && !hasDownloadedUpdate && !isCheckingUpdate,
          updateCheckedOnce = updateCheckedOnce,
          isCheckingUpdate = isCheckingUpdate,
          isDownloading = isDownloading,
          downloadProgress = exactProgress,
          hasDownloadedUpdate = hasDownloadedUpdate,
          pulseAlpha = pulseAlpha,
          onOpenUpdateDetail = onOpenUpdateDetail,
          onCancelDownload = onCancelDownload,
        )

        StudioHeroActionButtons(
          isCheckingUpdate = isCheckingUpdate,
          updateAvailable = updateAvailable,
          isDownloading = isDownloading,
          downloadProgress = exactProgress,
          hasDownloadedUpdate = hasDownloadedUpdate,
          onCheckUpdate = onCheckUpdate,
          onDownloadOrInstall = onDownloadOrInstall,
          onOpenChangelog = onOpenChangelog,
        )

        SonanceDivider()

        Column(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { prefsExpanded = !prefsExpanded }
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              painter = painterResource(R.drawable.tune),
              contentDescription = null,
              tint = palette.textMedium,
              modifier = Modifier.size(16.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.update_settings_title),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textHigh,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (!prefsExpanded) {
                Text(
                  text =
                    listOf(
                      if (autoUpdateEnabled) "Cek otomatis aktif" else "Cek otomatis mati",
                      if (updateNotificationsEnabled) "Notifikasi aktif" else "Notifikasi mati",
                    ).joinToString(" · "),
                  style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                  color = palette.textLow,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            Icon(
              painter = painterResource(R.drawable.expand_more),
              contentDescription = null,
              tint = palette.textMedium,
              modifier =
                Modifier.size(18.dp).graphicsLayer { rotationZ = chevronRotation },
            )
          }

          AnimatedVisibility(
            visible = prefsExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
          ) {
            Surface(
              modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
              shape = RoundedCornerShape(14.dp),
              color = palette.surface,
              border = BorderStroke(0.8.dp, palette.border),
            ) {
              Column(modifier = Modifier.fillMaxWidth()) {
                SonanceToggleRow(
                  icon = painterResource(R.drawable.sync),
                  title = stringResource(R.string.auto_check_updates),
                  subtitle = stringResource(R.string.auto_check_updates_desc),
                  checked = autoUpdateEnabled,
                  onCheckedChange = onToggleAutoUpdate,
                )
                SonanceDivider()
                SonanceToggleRow(
                  icon = painterResource(R.drawable.notification),
                  title = stringResource(R.string.update_notifications),
                  subtitle = stringResource(R.string.update_notifications_desc),
                  checked = updateNotificationsEnabled,
                  onCheckedChange = onToggleUpdateNotifications,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun StudioTelemetryBackdropCanvas(
  wavePhase: Float,
  accentColor: Color,
  isBusy: Boolean,
  isDownloading: Boolean,
  downloadProgress: Float,
  scanSweep: Float,
) {
  Canvas(modifier = Modifier.fillMaxWidth().height(140.dp)) {
    val w = size.width
    val h = size.height

    drawRect(
      brush =
        Brush.radialGradient(
          colors = listOf(accentColor.copy(alpha = if (isBusy) 0.22f else 0.14f), Color.Transparent),
          center = Offset(w * 0.85f, h * 0.25f),
          radius = w * 0.72f,
        )
    )

    if (isDownloading) {
      val fillWidth =
        if (downloadProgress >= 0f) (w * downloadProgress.coerceIn(0f, 1f)) else w
      if (fillWidth > 0f) {
        drawRect(
          brush =
            Brush.horizontalGradient(
              colors = listOf(accentColor.copy(alpha = 0.14f), Color.Transparent),
              startX = 0f,
              endX = fillWidth,
            ),
          size = Size(fillWidth, h),
        )
        val shimmerX = fillWidth * scanSweep
        drawRect(
          brush =
            Brush.horizontalGradient(
              colors = listOf(Color.Transparent, accentColor.copy(alpha = 0.18f), Color.Transparent),
              startX = shimmerX - w * 0.18f,
              endX = shimmerX + w * 0.18f,
            ),
          size = Size(fillWidth, h),
        )
      }
    } else if (isBusy) {
      val center = w * scanSweep
      drawRect(
        brush =
          Brush.horizontalGradient(
            colors =
              listOf(
                Color.Transparent,
                accentColor.copy(alpha = 0.16f),
                Color.Transparent,
              ),
            startX = center - w * 0.28f,
            endX = center + w * 0.28f,
          )
      )
    }

    val wavePath = Path()
    val baseline = h * 0.62f
    val steps = 42
    val ampBoost = if (isBusy) 1.35f else 1f
    for (i in 0..steps) {
      val t = i.toFloat() / steps
      val x = t * w
      val amp =
        (sin(t * 6.5f + wavePhase) * 9.dp.toPx() + sin(t * 13f - wavePhase * 1.4f) * 4.dp.toPx()) *
          (0.35f + t * 0.65f) *
          ampBoost
      val y = baseline + amp
      if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
    }
    drawPath(
      path = wavePath,
      color = accentColor.copy(alpha = if (isBusy) 0.34f else 0.18f),
      style = Stroke(width = (if (isBusy) 1.8 else 1.4).dp.toPx(), cap = StrokeCap.Round),
    )

    val barCount = 12
    val barWidth = 3.dp.toPx()
    val barGap = 4.dp.toPx()
    val startX = w - 16.dp.toPx() - (barCount * (barWidth + barGap))
    val maxBarH = 26.dp.toPx()
    for (b in 0 until barCount) {
      val norm = 0.28f + 0.72f * abs(sin(wavePhase * (if (isBusy) 2.1f else 1.3f) + b * 0.68f))
      val bh = maxBarH * norm
      val bx = startX + b * (barWidth + barGap)
      val by = 18.dp.toPx() + (maxBarH - bh)
      drawRoundRect(
        color = accentColor.copy(alpha = (if (isBusy) 0.36f else 0.22f) + norm * 0.28f),
        topLeft = Offset(bx, by),
        size = Size(barWidth, bh),
        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
      )
    }
  }
}

@Composable
private fun StudioTelemetryHeader(
  appName: String,
  iconRes: Int,
  accentColor: Color,
) {
  val palette = LocalSonancePalette.current
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Surface(
      modifier = Modifier.size(60.dp).reactiveTouchLoop(pressScale = 0.94f),
      shape = RoundedCornerShape(17.dp),
      border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
    ) {
      Image(
        painter = painterResource(iconRes),
        contentDescription = appName,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    }
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text(
        text = appName,
        style =
          MaterialTheme.typography.headlineSmall.copy(
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.3).sp,
          ),
        color = palette.textHigh,
      )
      Text(
        text = "Lossless & Hi-Res Audio Player",
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
        color = palette.textMedium,
      )
    }
  }
}

@Composable
private fun StudioUpdateConsoleBanner(
  updateStatusMessage: String?,
  updateAvailable: Boolean,
  updateIsError: Boolean,
  updateCheckedOnce: Boolean,
  isCheckingUpdate: Boolean,
  isDownloading: Boolean,
  downloadProgress: Float,
  hasDownloadedUpdate: Boolean,
  pulseAlpha: Float,
  onOpenUpdateDetail: () -> Unit,
  onCancelDownload: () -> Unit,
) {
  val palette = LocalSonancePalette.current
  AnimatedVisibility(
    visible = updateStatusMessage != null || isDownloading || isCheckingUpdate,
    enter = fadeIn() + expandVertically(),
    exit = fadeOut() + shrinkVertically(),
  ) {
    val activeAccent = if (hasDownloadedUpdate) Color(0xFF22C55E) else palette.accent
    val containerColor =
      when {
        updateIsError -> MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
        updateAvailable || isCheckingUpdate -> activeAccent.copy(alpha = 0.14f)
        else -> palette.surface
      }
    val borderColor =
      when {
        updateIsError -> MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
        updateAvailable || isCheckingUpdate -> activeAccent.copy(alpha = 0.45f)
        else -> palette.border
      }

    Surface(
      shape = RoundedCornerShape(12.dp),
      color = containerColor,
      border = BorderStroke(0.8.dp, borderColor),
      modifier =
        Modifier.fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .clickable(
            enabled = !isDownloading && !isCheckingUpdate && (updateAvailable || updateCheckedOnce),
            onClick = onOpenUpdateDetail,
          ),
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (isCheckingUpdate || isDownloading) {
            Box(
              modifier =
                Modifier.size(8.dp)
                  .clip(CircleShape)
                  .background(activeAccent.copy(alpha = pulseAlpha))
            )
          } else {
            Icon(
              painter =
                painterResource(
                  if (hasDownloadedUpdate || updateAvailable) R.drawable.new_release
                  else R.drawable.updated
                ),
              contentDescription = null,
              tint = if (updateIsError) MaterialTheme.colorScheme.error else activeAccent,
              modifier = Modifier.size(16.dp),
            )
          }
          Text(
            text = updateStatusMessage.orEmpty(),
            style =
              MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
              ),
            color = if (updateIsError) MaterialTheme.colorScheme.error else palette.textHigh,
            modifier = Modifier.weight(1f),
          )
          when {
            isDownloading -> {
              Text(
                text = "Batal",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textMedium,
                modifier =
                  Modifier.clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onCancelDownload)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
            updateAvailable -> {
              Text(
                text =
                  if (hasDownloadedUpdate) stringResource(R.string.install_chevron)
                  else "Changelog ›",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = activeAccent,
              )
            }
          }
        }
        if (isDownloading) {
          AnimatedDownloadProgressBar(
            progress = downloadProgress,
            accentColor = activeAccent,
            trackColor = palette.border,
          )
        }
      }
    }
  }
}

@Composable
private fun StudioHeroActionButtons(
  isCheckingUpdate: Boolean,
  updateAvailable: Boolean,
  isDownloading: Boolean,
  downloadProgress: Float,
  hasDownloadedUpdate: Boolean,
  onCheckUpdate: () -> Unit,
  onDownloadOrInstall: () -> Unit,
  onOpenChangelog: () -> Unit,
) {
  val palette = LocalSonancePalette.current
  val buttonColor = if (hasDownloadedUpdate) Color(0xFF22C55E) else palette.accent
  val actionTextColor = if (buttonColor.luminance() > 0.45f) Color(0xFF0E0E12) else Color.White

  val buttonState =
    when {
      isCheckingUpdate -> "checking"
      isDownloading -> "downloading"
      hasDownloadedUpdate -> "ready"
      updateAvailable -> "available"
      else -> "idle"
    }

  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Button(
      onClick = {
        when {
          hasDownloadedUpdate || updateAvailable -> onDownloadOrInstall()
          else -> onCheckUpdate()
        }
      },
      enabled = !isCheckingUpdate && !isDownloading,
      shape = RoundedCornerShape(12.dp),
      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
      colors =
        ButtonDefaults.buttonColors(
          containerColor = buttonColor,
          contentColor = actionTextColor,
          disabledContainerColor = buttonColor.copy(alpha = 0.85f),
          disabledContentColor = actionTextColor.copy(alpha = 0.9f),
        ),
      modifier = Modifier.weight(1.28f).height(42.dp).reactiveTouchLoop(pressScale = 0.97f),
    ) {
      AnimatedContent(
        targetState = buttonState,
        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
        label = "updater_button_state",
      ) { state ->
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          when (state) {
            "checking" -> {
              CircularProgressIndicator(
                modifier = Modifier.size(15.dp),
                strokeWidth = 2.dp,
                color = actionTextColor,
              )
              Spacer(Modifier.width(7.dp))
              Text(
                text = stringResource(R.string.checking_update),
                style = MaterialTheme.typography.labelLarge.copy(
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 12.2.sp,
                ),
                maxLines = 1,
              )
            }
            "downloading" -> {
              CircularProgressIndicator(
                modifier = Modifier.size(15.dp),
                strokeWidth = 2.dp,
                color = actionTextColor,
              )
              Spacer(Modifier.width(7.dp))
              Text(
                text =
                  if (downloadProgress >= 0f)
                    stringResource(R.string.downloading_percent, progressToPercent(downloadProgress))
                  else stringResource(R.string.downloading_update),
                style = MaterialTheme.typography.labelLarge.copy(
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 12.2.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            else -> {
              Icon(
                painter =
                  painterResource(
                    if (state == "ready" || state == "available") R.drawable.new_release
                    else R.drawable.update
                  ),
                contentDescription = null,
                modifier = Modifier.size(15.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text(
                text =
                  stringResource(
                    when (state) {
                      "ready" -> R.string.install_now
                      "available" -> R.string.download_and_install
                      else -> R.string.check_updates_action
                    }
                  ),
                style =
                  MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.2.sp,
                  ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }

    OutlinedButton(
      onClick = onOpenChangelog,
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, palette.borderHighlight),
      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
      colors =
        ButtonDefaults.outlinedButtonColors(
          containerColor = palette.surface,
          contentColor = palette.textHigh,
        ),
      modifier = Modifier.weight(0.92f).height(42.dp).reactiveTouchLoop(pressScale = 0.97f),
    ) {
      Icon(
        painter = painterResource(R.drawable.new_release),
        contentDescription = null,
        tint = palette.accent,
        modifier = Modifier.size(15.dp),
      )
      Spacer(Modifier.width(6.dp))
      Text(
        text = stringResource(R.string.release_notes),
        style =
          MaterialTheme.typography.labelLarge.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.5.sp,
          ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun TelemetryBadge(text: String, highlighted: Boolean = false) {
  val palette = LocalSonancePalette.current
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = if (highlighted) palette.accent.copy(alpha = 0.14f) else palette.surface,
    border =
      BorderStroke(
        0.6.dp,
        if (highlighted) palette.accent.copy(alpha = 0.4f) else palette.border,
      ),
  ) {
    Text(
      text = text,
      style =
        MaterialTheme.typography.labelSmall.copy(
          fontFamily = FontFamily.Monospace,
          fontWeight = FontWeight.SemiBold,
          fontSize = 10.5.sp,
        ),
      color = if (highlighted) palette.accent else palette.textMedium,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    )
  }
}

private data class WindParticle(
  val startX: Float,
  val startY: Float,
  val phaseOffset: Float,
  val speedMultiplier: Float,
  val lengthDp: Float,
  val radiusDp: Float,
  val isAccent: Boolean,
  val isStreak: Boolean,
)

private val CREATOR_WIND_PARTICLES =
  listOf(
    WindParticle(0.32f, 0.88f, 0.05f, 1f, 8f, 1.3f, false, true),
    WindParticle(0.46f, 0.96f, 0.31f, 1f, 0f, 1.5f, false, false),
    WindParticle(0.24f, 0.64f, 0.54f, 2f, 7f, 1.2f, true, true),
    WindParticle(0.58f, 0.92f, 0.72f, 1f, 0f, 1.4f, false, false),
    WindParticle(0.40f, 0.74f, 0.17f, 2f, 9f, 1.4f, false, true),
    WindParticle(0.66f, 0.98f, 0.88f, 1f, 6f, 1.3f, true, true),
    WindParticle(0.52f, 0.50f, 0.43f, 1f, 0f, 1.2f, false, false),
    WindParticle(0.74f, 0.86f, 0.63f, 2f, 8f, 1.5f, false, true),
    WindParticle(0.80f, 0.94f, 0.24f, 1f, 0f, 1.3f, true, false),
    WindParticle(0.36f, 0.42f, 0.79f, 1f, 7f, 1.2f, false, true),
    WindParticle(0.84f, 0.72f, 0.39f, 2f, 6f, 1.2f, false, true),
    WindParticle(0.62f, 0.68f, 0.92f, 1f, 0f, 1.5f, false, false),
  )

@Composable
private fun CreatorSignatureCard(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalSonancePalette.current
  val motion = rememberInfiniteTransition(label = "creator_noir_motion")

  val driftCycle by
    motion.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 6800, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "creator_drift",
    )
  val smokeWave by
    motion.animateFloat(
      initialValue = 0f,
      targetValue = (2f * PI).toFloat(),
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 5200, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "creator_smoke_wave",
    )
  val breathe by
    motion.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "creator_breathe",
    )
  val bladeSweep by
    motion.animateFloat(
      initialValue = -0.35f,
      targetValue = 1.65f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 3800, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "creator_blade_sweep",
    )

  Surface(
    modifier =
      modifier
        .reactiveTouchLoop(pressScale = 0.98f)
        .clip(RoundedCornerShape(22.dp))
        .clickable(onClick = onClick),
    shape = RoundedCornerShape(22.dp),
    color = Color.Black,
    border =
      BorderStroke(
        width = 1.dp,
        color = palette.borderHighlight.copy(alpha = 0.55f + breathe * 0.25f),
      ),
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      // Wide 16:9 monochrome katana & dragon-ink portrait framed on right-center with breathing parallax
      Image(
        painter = painterResource(R.drawable.dev_vexxxz_silhouette),
        contentDescription = "Vexxxz",
        contentScale = ContentScale.Crop,
        alignment = Alignment.Center,
        modifier =
          Modifier.matchParentSize().graphicsLayer {
            val scale = 1.02f + breathe * 0.035f
            scaleX = scale
            scaleY = scale
            translationY = (0.5f - breathe) * 3.dp.toPx()
          },
      )

      // Custom katana-noir motion aligned to the right-framed 16:9 silhouette
      Canvas(modifier = Modifier.matchParentSize()) {
        val w = size.width
        val h = size.height

        // 1. Subtle rim aura behind shoulder, hair & katana contour
        drawRect(
          brush =
            Brush.radialGradient(
              colors =
                listOf(
                  Color(0xFFD5DFEE).copy(alpha = 0.09f + breathe * 0.07f),
                  palette.accent.copy(alpha = 0.05f + breathe * 0.04f),
                  Color.Transparent,
                ),
              center = Offset(w * 0.65f, h * 0.36f),
              radius = w * 0.44f,
            ),
          blendMode = BlendMode.Screen,
        )

        // 2. Curling dragon-ink smoke ribbons rising gently around the back & robe
        for (ribbonIdx in 0..2) {
          val ribbonPhase = smokeWave + ribbonIdx * 1.9f
          val baseX = w * (0.58f + ribbonIdx * 0.085f)
          val topY = h * (0.20f + ribbonIdx * 0.06f)
          val botY = h * 0.96f
          val smokePath = Path()
          val segs = 28
          for (s in 0..segs) {
            val t = s.toFloat() / segs
            val y = botY - (botY - topY) * t
            val curl =
              sin(t * 5.2f - ribbonPhase) * (10.dp.toPx() * (0.4f + t * 0.7f)) +
                sin(t * 9.5f + ribbonPhase * 0.6f) * 3.5.dp.toPx()
            val x = baseX + curl
            if (s == 0) smokePath.moveTo(x, y) else smokePath.lineTo(x, y)
          }
          drawPath(
            path = smokePath,
            brush =
              Brush.verticalGradient(
                0.0f to Color.Transparent,
                0.45f to Color(0xFFC8D3E4).copy(alpha = 0.16f - ribbonIdx * 0.03f),
                0.85f to palette.accent.copy(alpha = 0.09f),
                1.0f to Color.Transparent,
                startY = topY,
                endY = botY,
              ),
            style =
              Stroke(
                width = (10f - ribbonIdx * 2f).dp.toPx(),
                cap = StrokeCap.Round,
              ),
            blendMode = BlendMode.Screen,
          )
        }

        // 3. Sharp metallic katana edge glint + faint wide slash shimmer arc
        if (bladeSweep in -0.2f..1.25f) {
          val glintY = h * bladeSweep
          val glintX = w * (0.505f + bladeSweep * 0.125f)
          val sweepFade = sin((bladeSweep.coerceIn(0f, 1f) * PI).toDouble()).toFloat()

          rotate(degrees = -11f, pivot = Offset(glintX, glintY)) {
            drawRoundRect(
              brush =
                Brush.verticalGradient(
                  colors =
                    listOf(
                      Color.Transparent,
                      Color(0xFFE6EEF9).copy(alpha = 0.48f),
                      Color.White.copy(alpha = 0.88f),
                      Color(0xFFE6EDF8).copy(alpha = 0.32f),
                      Color.Transparent,
                    ),
                  startY = glintY - 42.dp.toPx(),
                  endY = glintY + 42.dp.toPx(),
                ),
              topLeft = Offset(glintX - 2.2.dp.toPx(), glintY - 42.dp.toPx()),
              size = Size(4.4.dp.toPx(), 84.dp.toPx()),
              cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx()),
              blendMode = BlendMode.Screen,
            )
          }

          if (sweepFade > 0.05f) {
            val arcPath =
              Path().apply {
                moveTo(w * 0.44f, glintY - 12.dp.toPx())
                quadraticTo(
                  glintX + 34.dp.toPx(),
                  glintY + 10.dp.toPx(),
                  w * 0.92f,
                  glintY + 34.dp.toPx(),
                )
              }
            drawPath(
              path = arcPath,
              brush =
                Brush.horizontalGradient(
                  colors =
                    listOf(
                      Color.Transparent,
                      Color.White.copy(alpha = 0.30f * sweepFade),
                      palette.accent.copy(alpha = 0.19f * sweepFade),
                      Color.Transparent,
                    )
                ),
              style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
              blendMode = BlendMode.Screen,
            )
          }
        }

        // 4. Wind-swept silver ash & sparks drifting diagonally across the night void
        CREATOR_WIND_PARTICLES.forEach { p ->
          val progress = (driftCycle * p.speedMultiplier + p.phaseOffset) % 1f
          val travelX = w * 0.28f * progress
          val travelY = h * 0.72f * progress
          val wave =
            sin((progress * 2f * PI + p.phaseOffset * 6.28).toDouble()).toFloat() * 5.dp.toPx()
          val x = w * p.startX + travelX + wave
          val y = h * p.startY - travelY
          val fade = sin((progress * PI).toDouble()).toFloat().coerceIn(0f, 1f)
          val color =
            if (p.isAccent) palette.accent else Color(0xFFE7EEF8)
          val alpha = fade * if (p.isAccent) 0.62f else 0.50f

          if (p.isStreak) {
            val len = p.lengthDp.dp.toPx()
            drawLine(
              color = color.copy(alpha = alpha),
              start = Offset(x, y),
              end = Offset(x + len * 0.7f, y - len),
              strokeWidth = p.radiusDp.dp.toPx(),
              cap = StrokeCap.Round,
              blendMode = BlendMode.Screen,
            )
          } else {
            drawCircle(
              color = color.copy(alpha = alpha),
              radius = p.radiusDp.dp.toPx(),
              center = Offset(x, y),
              blendMode = BlendMode.Screen,
            )
          }
        }
      }

      Box(
        modifier =
          Modifier.matchParentSize()
            .background(
              Brush.verticalGradient(
                0.0f to Color.Transparent,
                0.68f to Color.Transparent,
                1.0f to Color(0xFF040406).copy(alpha = 0.86f),
              )
            )
      )

      Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color(0xB80B0B10),
        border = BorderStroke(0.6.dp, palette.accent.copy(alpha = 0.45f + breathe * 0.25f)),
        modifier = Modifier.align(Alignment.TopStart).padding(16.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
          Box(
            modifier =
              Modifier.size(5.5.dp)
                .clip(CircleShape)
                .background(palette.accent.copy(alpha = 0.5f + breathe * 0.5f))
          )
          Text(
            text = "CREATOR",
            style =
              MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                letterSpacing = 1.sp,
              ),
            color = palette.accent,
          )
        }
      }

      Column(
        modifier =
          Modifier.align(Alignment.BottomStart)
            .fillMaxWidth(0.46f)
            .padding(start = 16.dp, bottom = 16.dp, end = 8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Text(
          text = "Vexxxz",
          style =
            MaterialTheme.typography.titleLarge.copy(
              fontWeight = FontWeight.ExtraBold,
              fontSize = 22.sp,
              letterSpacing = (-0.3).sp,
            ),
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = stringResource(R.string.developer_role),
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
          color = Color(0xFFD4D4DC),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = "github.com/Vexxxz ↗",
          style =
            MaterialTheme.typography.labelSmall.copy(
              fontFamily = FontFamily.Monospace,
              fontSize = 11.sp,
            ),
          color = palette.accent,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun CommunityBentoTile(
  icon: Painter,
  title: String,
  subtitle: String,
  accentIcon: Boolean,
  isHighlighted: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalSonancePalette.current
  Surface(
    modifier =
      modifier
        .reactiveTouchLoop(pressScale = 0.96f)
        .clip(RoundedCornerShape(18.dp))
        .clickable(onClick = onClick),
    shape = RoundedCornerShape(18.dp),
    color = if (isHighlighted) palette.accent.copy(alpha = 0.1f) else palette.card,
    border =
      BorderStroke(
        width = if (isHighlighted) 1.3.dp else 1.dp,
        color = if (isHighlighted) palette.accent.copy(alpha = 0.65f) else palette.border,
      ),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(14.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier.size(32.dp)
              .clip(RoundedCornerShape(9.dp))
              .background(if (accentIcon) palette.accent.copy(alpha = 0.14f) else palette.surface)
              .border(
                0.6.dp,
                if (accentIcon) palette.accent.copy(alpha = 0.4f) else palette.borderHighlight,
                RoundedCornerShape(9.dp),
              ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            painter = icon,
            contentDescription = null,
            tint = if (accentIcon) palette.accent else palette.textHigh,
            modifier = Modifier.size(16.dp),
          )
        }
        Text(text = "↗", style = MaterialTheme.typography.labelMedium, color = palette.textLow)
      }

      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style =
            MaterialTheme.typography.titleSmall.copy(
              fontWeight = FontWeight.Bold,
              fontSize = 13.5.sp,
            ),
          color = palette.textHigh,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
          color = palette.textMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

private suspend fun fetchGithubContributors(): List<AboutContributor> =
  withContext(Dispatchers.IO) {
    runCatching {
        val connection =
          (URL(GITHUB_CONTRIBUTORS_API).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/vnd.github+json")
          }
        val json = connection.inputStream.bufferedReader().use { it.readText() }
        val array = JSONArray(json)
        buildList {
          add(PRIMARY_MAINTAINER)
          for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val login = obj.getString("login")
            if (!login.equals(PRIMARY_MAINTAINER.login, ignoreCase = true)) {
              add(
                AboutContributor(
                  login = login,
                  avatarUrl = obj.getString("avatar_url"),
                  htmlUrl = obj.getString("html_url"),
                )
              )
            }
          }
        }
      }
      .getOrDefault(listOf(PRIMARY_MAINTAINER))
  }
