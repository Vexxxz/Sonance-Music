package vex.sonance.app.system.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.navigation.NavHostController
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import coil3.compose.AsyncImage
import java.io.File
import java.net.URL
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.regex.Pattern
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import vex.sonance.app.BuildConfig
import vex.sonance.app.R
import vex.sonance.app.system.updater.downloadmanager.DownloadNotificationManager
import vex.sonance.app.system.updater.downloadmanager.UpdateDownloadWorker
import vex.sonance.app.ui.component.AnimatedActionButton
import vex.sonance.app.ui.component.AnimatedDownloadProgressBar
import vex.sonance.app.ui.component.ChangelogItem
import vex.sonance.app.ui.component.ErrorSnackbar
import vex.sonance.app.ui.component.ExpressiveIconButton
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageStatusStrip
import vex.sonance.app.ui.component.StageTopHeader
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.component.detachedItemShape
import vex.sonance.app.ui.component.endItemShape
import vex.sonance.app.ui.component.leadingItemShape
import vex.sonance.app.ui.component.middleItemShape
import vex.sonance.app.ui.component.parseMarkdown
import vex.sonance.app.ui.utils.parseMarkdownToSections

data class ChangelogSection(val title: String, val items: List<String>)

sealed class SonanceUpdateStatus {
  object Idle : SonanceUpdateStatus()

  object Checking : SonanceUpdateStatus()

  data class Available(
    val version: String,
    val changelog: List<ChangelogSection>,
    val size: String,
    val releaseDate: String,
    val description: String?,
    val imageUrl: String?,
    val apkUrl: String?,
  ) : SonanceUpdateStatus()

  data class NoUpdate(val version: String) : SonanceUpdateStatus()

  data class Error(val message: String) : SonanceUpdateStatus()
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UpdateScreen(navController: NavHostController) {
  val colors = SonanceStageTokens.colors
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var status by remember {
    mutableStateOf<SonanceUpdateStatus>(SonanceUpdateStatus.NoUpdate(BuildConfig.VERSION_NAME))
  }
  var isDownloading by remember { mutableStateOf(false) }
  var downloadProgress by remember { mutableStateOf(0f) }
  var downloadedBytes by remember { mutableStateOf(0L) }
  var totalBytes by remember { mutableStateOf(-1L) }
  var isDownloadComplete by remember { mutableStateOf(false) }
  var downloadedFile by remember { mutableStateOf<File?>(null) }
  val snackbarHostState = remember { SnackbarHostState() }

  val autoUpdateCheckEnabled = getAutoUpdateCheckSetting(context)

  LaunchedEffect(Unit) { DownloadNotificationManager.initialize(context) }

  LaunchedEffect(Unit) {
    WorkManager.getInstance(context)
      .getWorkInfosForUniqueWorkLiveData("update_download")
      .observeForever { workInfos ->
        val workInfo = workInfos?.firstOrNull() ?: return@observeForever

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
                isDownloadComplete = true
                downloadProgress = 1f
              } else {
                downloadedFile = null
                isDownloadComplete = false
                downloadProgress = 0f
              }
            }
          }
          WorkInfo.State.FAILED -> {
            isDownloading = false
            downloadedBytes = 0L
            totalBytes = -1L
            scope.launch {
              snackbarHostState.showSnackbar(context.getString(R.string.download_failed))
            }
          }
          WorkInfo.State.CANCELLED -> {
            isDownloading = false
            downloadProgress = 0f
            downloadedBytes = 0L
            totalBytes = -1L
          }
          else -> {}
        }
      }
  }

  LaunchedEffect(isDownloadComplete, downloadedFile) {
    if (isDownloadComplete && downloadedFile != null) {
      if (!downloadedFile!!.exists()) {
        isDownloadComplete = false
        downloadedFile = null
        downloadProgress = 0f
      }
    }
  }

  fun triggerUpdateCheck() {
    status = SonanceUpdateStatus.Checking
    scope.launch {
      delay(1000L)
      checkForUpdate(
        context = context,
        onSuccess = { tag, isAvailable, changelog, size, date, description, imageUrl, apkUrl ->
          saveLastCheckedTime(
            context,
            LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMMM yyyy, h:mm a")),
          )
          saveUpdateAvailableState(context, isAvailable)
          status =
            if (isAvailable) {
              SonanceUpdateStatus.Available(
                version = tag,
                changelog = changelog,
                size = size,
                releaseDate = date,
                description = description,
                imageUrl = imageUrl,
                apkUrl = apkUrl,
              )
            } else {
              SonanceUpdateStatus.NoUpdate(tag)
            }
        },
        onError = {
          status = SonanceUpdateStatus.Error(context.getString(R.string.cant_check_updates))
        },
      )
    }
  }

  LaunchedEffect(Unit) {
    if (autoUpdateCheckEnabled) {
      triggerUpdateCheck()
    }
  }

  Scaffold(
    topBar = {
      val headerTitle =
        if (status is SonanceUpdateStatus.Available) {
          "${stringResource(R.string.new_update)} ${(status as SonanceUpdateStatus.Available).version}"
        } else {
          stringResource(R.string.settings_check_updates_title)
        }
      StageTopHeader(
        kicker = "v${BuildConfig.VERSION_NAME}",
        title = headerTitle,
        onBack = { navController.navigateUp() },
        modifier =
          Modifier.background(colors.canvas)
            .padding(horizontal = 16.dp, vertical = 10.dp),
      )
    },
    bottomBar = {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .background(colors.tray)
            .border(1.dp, colors.border)
            .padding(WindowInsets.navigationBars.asPaddingValues())
            .padding(horizontal = 20.dp, vertical = 14.dp),
      ) {
        when (val currentStatus = status) {
          is SonanceUpdateStatus.Idle,
          is SonanceUpdateStatus.Checking,
          is SonanceUpdateStatus.NoUpdate,
          is SonanceUpdateStatus.Error -> {
            StageActionButton(
              label = stringResource(R.string.check_for_update),
              onClick = { triggerUpdateCheck() },
              enabled = currentStatus !is SonanceUpdateStatus.Checking && !isDownloading,
              modifier = Modifier.fillMaxWidth(),
              fillWidth = true,
              tone = StageButtonTone.Primary,
            )
          }
          is SonanceUpdateStatus.Available -> {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              StageActionButton(
                label = stringResource(R.string.later),
                onClick = { navController.navigateUp() },
                modifier = Modifier.weight(1f),
                enabled = !isDownloading,
                tone = StageButtonTone.Secondary,
              )
              val exactProgress =
                resolveExactProgress(downloadProgress, downloadedBytes, totalBytes)
              StageActionButton(
                label =
                  if (isDownloading) {
                    if (exactProgress >= 0f) "${progressToPercent(exactProgress)}%"
                    else stringResource(R.string.downloading_update)
                  }
                  else if (isDownloadComplete) stringResource(R.string.install)
                  else stringResource(R.string.update_available),
                onClick = {
                  if (isDownloadComplete) {
                    val file = downloadedFile
                    if (file == null || !file.exists()) {
                      isDownloadComplete = false
                      downloadedFile = null
                      downloadProgress = 0f
                      return@StageActionButton
                    }
                    launchApkInstaller(context, file)
                  } else {
                    val urlToDownload =
                      currentStatus.apkUrl
                        ?: "https://github.com/Vexxxz/Sonance/releases/download/${currentStatus.version}/sonance.apk"
                    enqueueUpdateDownload(context, urlToDownload, currentStatus.version, currentStatus.size)
                    isDownloading = true
                  }
                },
                modifier = Modifier.weight(1f),
                enabled = !isDownloading || isDownloadComplete,
                tone = StageButtonTone.Primary,
              )
            }
          }
        }
      }
    },
    snackbarHost = { ErrorSnackbar(hostState = snackbarHostState) },
    containerColor = colors.canvas,
    modifier = Modifier.widthIn(max = 700.dp).fillMaxSize(),
  ) { padding ->
    Box(modifier = Modifier.fillMaxSize().padding(padding)) {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        item {
          val contentModifier =
            if (status is SonanceUpdateStatus.Available) {
              Modifier.fillMaxWidth()
            } else {
              Modifier.fillParentMaxSize()
            }

          Box(modifier = contentModifier, contentAlignment = Alignment.Center) {
            when (val currentStatus = status) {
              is SonanceUpdateStatus.Checking -> {
                androidx.compose.material3.ContainedLoadingIndicator(
                  modifier = Modifier.size(64.dp)
                )
              }
              is SonanceUpdateStatus.NoUpdate -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                  Icon(
                    painter = painterResource(R.drawable.deployed_app_update),
                    contentDescription = null,
                    modifier = Modifier.size(110.dp),
                    tint = colors.accent,
                  )
                  Spacer(modifier = Modifier.height(20.dp))
                  Text(
                    text = stringResource(R.string.on_latest_version),
                    style = SonanceStageTokens.type.stageDisplay,
                    color = colors.inkPrimary,
                    textAlign = TextAlign.Center,
                  )
                  Spacer(modifier = Modifier.height(6.dp))
                  Text(
                    text = stringResource(R.string.current_version_v, currentStatus.version),
                    style = SonanceStageTokens.type.body,
                    color = colors.inkSecondary,
                    textAlign = TextAlign.Center,
                  )
                }
              }
              is SonanceUpdateStatus.Error -> {
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                  Icon(
                    painter = painterResource(R.drawable.error),
                    contentDescription = null,
                    modifier = Modifier.size(88.dp),
                    tint = colors.error,
                  )
                  StageStatusStrip(
                    message = currentStatus.message,
                    isError = true,
                  )
                }
              }
              is SonanceUpdateStatus.Available -> {
                Column(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalAlignment = Alignment.Start,
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Column(
                    modifier =
                      Modifier.fillMaxWidth()
                        .clip(SonanceStageTokens.shapes.sleeve)
                        .background(colors.tray)
                        .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.sleeve)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Text(
                      text = stringResource(R.string.release_date_v, currentStatus.releaseDate),
                      style = SonanceStageTokens.type.caption,
                      color = colors.inkSecondary,
                    )
                    Text(
                      text = stringResource(R.string.update_size_v, currentStatus.size),
                      style = SonanceStageTokens.type.numericTabular,
                      color = colors.accent,
                    )
                  }

                  if (!currentStatus.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                      model = currentStatus.imageUrl,
                      contentDescription = null,
                      modifier =
                        Modifier.fillMaxWidth()
                          .height(200.dp)
                          .clip(SonanceStageTokens.shapes.sleeve)
                          .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.sleeve),
                      contentScale = ContentScale.Crop,
                    )
                  }
                  if (!currentStatus.description.isNullOrBlank()) {
                    val annotatedText = currentStatus.description.parseMarkdown()

                    ClickableText(
                      text = annotatedText,
                      onClick = { offset ->
                        annotatedText
                          .getStringAnnotations("URL", offset, offset)
                          .firstOrNull()
                          ?.let {
                            ContextCompat.startActivity(
                              context,
                              Intent(Intent.ACTION_VIEW, Uri.parse(it.item)),
                              null,
                            )
                          }
                      },
                      style =
                        SonanceStageTokens.type.body.copy(
                          color = colors.inkSecondary,
                          lineHeight = 20.sp,
                        ),
                    )
                  }

                  currentStatus.changelog.forEach { section ->
                    Column(
                      modifier =
                        Modifier.fillMaxWidth()
                          .clip(SonanceStageTokens.shapes.row)
                          .background(colors.sleeve)
                          .border(1.dp, colors.border, SonanceStageTokens.shapes.row)
                          .padding(14.dp),
                      verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Text(
                        text = section.title.uppercase(),
                        style = SonanceStageTokens.type.microTag.copy(fontWeight = FontWeight.Bold),
                        color = colors.accent,
                      )
                      section.items.forEach { item ->
                        Text(
                          text = "• $item",
                          style = SonanceStageTokens.type.body,
                          color = colors.inkPrimary,
                        )
                      }
                    }
                  }

                  if (isDownloading) {
                    AnimatedDownloadProgressBar(
                      progress = resolveExactProgress(downloadProgress, downloadedBytes, totalBytes),
                      accentColor = colors.accent,
                      trackColor = colors.border,
                    )
                  }
                }
              }
              else -> {}
            }
          }
        }
      }
    }
  }
}

const val PREFS_NAME = "settings"
const val KEY_AUTO_UPDATE_CHECK = "auto_update_check"
const val KEY_LAST_CHECKED_TIME = "last_checked_time"
const val KEY_BETA_UPDATES = "beta_updates"
const val KEY_UPDATE_AVAILABLE = "update_available"

fun getUpdateAvailableState(context: Context): Boolean {
  val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  return sharedPrefs.getBoolean(KEY_UPDATE_AVAILABLE, false)
}

fun saveUpdateAvailableState(context: Context, available: Boolean) {
  val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  sharedPrefs.edit().putBoolean(KEY_UPDATE_AVAILABLE, available).apply()
}

fun getAutoUpdateCheckSetting(context: Context): Boolean {
  val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  return sharedPrefs.getBoolean(KEY_AUTO_UPDATE_CHECK, true)
}

fun saveAutoUpdateCheckSetting(context: Context, enabled: Boolean) {
  val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  sharedPrefs.edit().putBoolean(KEY_AUTO_UPDATE_CHECK, enabled).apply()
}

const val KEY_UPDATE_NOTIFICATIONS = "update_notifications"

fun getUpdateNotificationsSetting(context: Context): Boolean {
  val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  return sharedPrefs.getBoolean(KEY_UPDATE_NOTIFICATIONS, true)
}

fun saveUpdateNotificationsSetting(context: Context, enabled: Boolean) {
  val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  sharedPrefs.edit().putBoolean(KEY_UPDATE_NOTIFICATIONS, enabled).apply()
}

fun saveLastCheckedTime(context: Context, timestamp: String) {
  val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  sharedPrefs.edit().putString(KEY_LAST_CHECKED_TIME, timestamp).apply()
}

fun getLastCheckedTime(context: Context): String {
  val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  return sharedPrefs.getString(KEY_LAST_CHECKED_TIME, "") ?: ""
}

fun getBetaUpdatesSetting(context: Context): Boolean {
  val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  return sharedPrefs.getBoolean(KEY_BETA_UPDATES, false)
}

fun saveBetaUpdatesSetting(context: Context, enabled: Boolean) {
  val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  sharedPrefs.edit().putBoolean(KEY_BETA_UPDATES, enabled).apply()
}

private fun formatGitHubDate(githubDate: String): String =
  try {
    val githubFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'")
    val displayFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy, h:mm a")
    val dateTime = LocalDateTime.parse(githubDate, githubFormatter)
    dateTime.format(displayFormatter)
  } catch (e: Exception) {
    githubDate
  }

private fun parseVersionNumbers(version: String): List<Int> {
  val clean = version.trim().removePrefix("v").removePrefix("V").removePrefix("b").removePrefix("B")
  val mainVersion = clean.split("-", " ").firstOrNull() ?: clean
  return Regex("""\d+""").findAll(mainVersion).mapNotNull { it.value.toIntOrNull() }.toList()
}

/**
 * Validasi apakah versi baru benar-benar LEBIH BARU dari versi saat ini. Mengekstrak angka semver
 * (misal "1.4 Beta" -> [1, 4]) agar tidak salah membaca string berakhiran kata non-digit (seperti
 * "Beta" yang sebelumnya gagal di-parse).
 */
fun isNewerVersion(latestVersion: String, currentVersion: String): Boolean {
  val latestParts = parseVersionNumbers(latestVersion)
  val currentParts = parseVersionNumbers(currentVersion)

  if (latestParts.isEmpty() || currentParts.isEmpty()) {
    val tClean = latestVersion.removePrefix("b").removePrefix("v").trim()
    val cClean = currentVersion.removePrefix("b").removePrefix("v").trim()
    return tClean.isNotEmpty() && tClean != cClean
  }

  val maxLen = maxOf(latestParts.size, currentParts.size)
  for (i in 0 until maxLen) {
    val latest = latestParts.getOrElse(i) { 0 }
    val current = currentParts.getOrElse(i) { 0 }
    if (latest > current) return true
    if (latest < current) return false
  }

  val latestIsBeta =
    latestVersion.contains("beta", ignoreCase = true) || latestVersion.startsWith("b")
  val currentIsBeta =
    currentVersion.contains("beta", ignoreCase = true) || currentVersion.startsWith("b")
  if (currentIsBeta && !latestIsBeta) return true

  return false
}

internal data class ReleaseCandidate(
  val tagName: String,
  val versionCode: Int = -1,
  val changelogList: List<ChangelogSection>,
  val apkSizeInMB: String,
  val formattedReleaseDate: String,
  val description: String?,
  val imageUrl: String?,
  val apkDownloadUrl: String,
)

private fun isCandidateNewer(
  candidate: ReleaseCandidate,
  currentVersionName: String,
  currentVersionCode: Int,
): Boolean {
  if (candidate.versionCode > 0 && currentVersionCode > 0) {
    if (candidate.versionCode > currentVersionCode) return true
    if (candidate.versionCode < currentVersionCode) return false
  }
  return isNewerVersion(candidate.tagName, currentVersionName)
}

internal fun parseWebReleaseCandidateJson(
  json: String,
  currentVersionName: String = BuildConfig.VERSION_NAME,
  currentVersionCode: Int = BuildConfig.VERSION_CODE,
): ReleaseCandidate? {
  val obj = JSONObject(json)
  val tagName = obj.optString("tag_name", obj.optString("version", ""))
  val versionCode = obj.optInt("version_code", -1)
  val apkUrl = obj.optString("download_url", obj.optString("apk_url", ""))
  if (tagName.isBlank() || apkUrl.isBlank()) return null

  val apkSize = obj.optString("apk_size", "76.4 MB")
  val pubDate = obj.optString("published_at", "")
  val formattedDate = if (pubDate.isNotEmpty()) formatGitHubDate(pubDate) else ""
  val description = obj.optString("description").takeIf { it.isNotEmpty() }
  val imageUrl = obj.optString("image_url").takeIf { it.isNotEmpty() }

  val patchObj = obj.optJSONObject("patch")
  val isSameMainRelease = !isNewerVersion(tagName, currentVersionName)
  val isPatchNewerByCode = versionCode > currentVersionCode && currentVersionCode > 0
  val patchChangelog = patchObj?.let { parseJsonChangelogList(it) }.orEmpty()
  val patchDescription = patchObj?.optString("description")?.takeIf { it.isNotBlank() }
  val usePatchNotes =
    patchObj != null &&
      isSameMainRelease &&
      isPatchNewerByCode &&
      (patchChangelog.isNotEmpty() || !patchDescription.isNullOrBlank())

  if (usePatchNotes) {
    val patchTag = patchObj?.optString("tag_name")?.takeIf { it.isNotBlank() } ?: "Update Kecil"
    val patchPubDate = patchObj?.optString("published_at", "").orEmpty()
    val effectiveDate =
      if (patchPubDate.isNotEmpty()) formatGitHubDate(patchPubDate) else formattedDate
    return ReleaseCandidate(
      tagName = "$tagName ($patchTag)",
      versionCode = versionCode,
      changelogList = patchChangelog,
      apkSizeInMB = apkSize,
      formattedReleaseDate = effectiveDate,
      description = patchDescription,
      imageUrl = imageUrl,
      apkDownloadUrl = apkUrl,
    )
  }

  val changelogList = parseJsonChangelogList(obj)
  return ReleaseCandidate(
    tagName = tagName,
    versionCode = versionCode,
    changelogList = changelogList,
    apkSizeInMB = apkSize,
    formattedReleaseDate = formattedDate,
    description = description,
    imageUrl = imageUrl,
    apkDownloadUrl = apkUrl,
  )
}

private fun fetchWebReleaseCandidate(context: Context): ReleaseCandidate? {
  return try {
    val conn =
      (URL("https://sonance-web.vercel.app/latest.json").openConnection()
          as java.net.HttpURLConnection)
        .apply {
          connectTimeout = 6000
          readTimeout = 6000
          setRequestProperty("User-Agent", "Sonance-Android/${BuildConfig.VERSION_NAME}")
        }
    if (conn.responseCode != 200) return null
    val json = conn.inputStream.bufferedReader().use { it.readText() }
    parseWebReleaseCandidateJson(json)
  } catch (e: Exception) {
    Log.w("UpdateCheck", "Web release manifest fetch failed: ${e.message}")
    null
  }
}

private fun fetchGitHubReleaseCandidate(context: Context): ReleaseCandidate? {
  return try {
    val conn =
      (URL("https://api.github.com/repos/Vexxxz/Sonance/releases/latest").openConnection()
          as java.net.HttpURLConnection)
        .apply {
          connectTimeout = 7000
          readTimeout = 7000
          setRequestProperty("User-Agent", "Sonance-Android/${BuildConfig.VERSION_NAME}")
          setRequestProperty("Accept", "application/vnd.github.v3+json")
        }
    if (conn.responseCode != 200) return null
    val json = conn.inputStream.bufferedReader().use { it.readText() }
    val targetRelease = JSONObject(json)
    val tagWithPrefix = targetRelease.getString("tag_name")

    val changelogList = mutableListOf<ChangelogSection>()
    var description: String? = null
    var imageUrl: String? = null

    try {
      val changelogConn =
        (URL("https://github.com/Vexxxz/Sonance/releases/download/$tagWithPrefix/changelog.json")
            .openConnection() as java.net.HttpURLConnection)
          .apply {
            connectTimeout = 5000
            readTimeout = 5000
          }
      if (changelogConn.responseCode == 200) {
        val changelogJson = changelogConn.inputStream.bufferedReader().use { it.readText() }
        val changelogData = JSONObject(changelogJson)
        description = changelogData.optString("description").takeIf { it.isNotEmpty() }
        imageUrl = changelogData.optString("image").takeIf { it.isNotEmpty() }
        val changelogArray = changelogData.getJSONArray("changelog")
        for (j in 0 until changelogArray.length()) {
          val sectionObj = changelogArray.getJSONObject(j)
          val title = sectionObj.getString("title")
          val itemsArray = sectionObj.getJSONArray("items")
          val itemsList = mutableListOf<String>()
          for (k in 0 until itemsArray.length()) {
            itemsList.add(itemsArray.getString(k))
          }
          changelogList.add(ChangelogSection(title, itemsList))
        }
      } else {
        throw Exception("changelog.json not found on GitHub release")
      }
    } catch (_: Exception) {
      var body = targetRelease.optString("body", context.getString(R.string.no_changelog_available))
      val imageRegex = Regex("!\\[(.*?)\\]\\((.*?)\\)")
      val match = imageRegex.find(body)
      if (match != null) {
        imageUrl = match.groupValues[2]
        body = body.replace(match.value, "").trim()
      }
      val (parsedDesc, parsedSections) = parseMarkdownToSections(body)
      description = parsedDesc ?: body.takeIf { parsedSections.isEmpty() }
      changelogList.addAll(parsedSections)
    }

    val publishedAt = targetRelease.optString("published_at", "")
    val formattedReleaseDate = if (publishedAt.isNotEmpty()) formatGitHubDate(publishedAt) else ""
    val assets = targetRelease.optJSONArray("assets") ?: JSONArray()

    var apkSizeInMB = ""
    var apkDownloadUrl = ""
    for (j in 0 until assets.length()) {
      val asset = assets.getJSONObject(j)
      val assetName = asset.getString("name")
      if (
        assetName.endsWith(".apk", ignoreCase = true) && !assetName.lowercase().contains("debug")
      ) {
        val apkSizeInBytes = asset.getLong("size")
        apkSizeInMB = String.format("%.1f", apkSizeInBytes / (1024.0 * 1024.0))
        apkDownloadUrl = asset.getString("browser_download_url")
        break
      }
    }

    if (apkDownloadUrl.isEmpty()) return null

    ReleaseCandidate(
      tagName = tagWithPrefix,
      versionCode = -1,
      changelogList = changelogList,
      apkSizeInMB = apkSizeInMB,
      formattedReleaseDate = formattedReleaseDate,
      description = description,
      imageUrl = imageUrl,
      apkDownloadUrl = apkDownloadUrl,
    )
  } catch (e: Exception) {
    Log.w("UpdateCheck", "GitHub release fetch failed: ${e.message}")
    null
  }
}

suspend fun checkForUpdate(
  context: Context,
  onSuccess:
    (
      tag: String,
      isAvailable: Boolean,
      changelog: List<ChangelogSection>,
      size: String,
      date: String,
      description: String?,
      imageUrl: String?,
      apkUrl: String?,
    ) -> Unit,
  onError: () -> Unit,
) {
  withContext(Dispatchers.IO) {
    try {
      val currentVersion = BuildConfig.VERSION_NAME
      val currentVersionCode = BuildConfig.VERSION_CODE

      // 1. Ambil rilis dari Web Manifest (Vercel CDN)
      val webCandidate = fetchWebReleaseCandidate(context)

      // 2. Ambil rilis dari GitHub Releases API
      val ghCandidate = fetchGitHubReleaseCandidate(context)

      // 3. Tentukan kandidat rilis: hanya pilih rilis yang benar-benar LEBIH BARU
      val chosenCandidate =
        when {
          webCandidate != null &&
            isCandidateNewer(webCandidate, currentVersion, currentVersionCode) -> webCandidate
          ghCandidate != null &&
            isCandidateNewer(ghCandidate, currentVersion, currentVersionCode) -> ghCandidate
          else -> null
        }

      if (chosenCandidate != null) {
        withContext(Dispatchers.Main) {
          onSuccess(
            chosenCandidate.tagName,
            true,
            chosenCandidate.changelogList,
            chosenCandidate.apkSizeInMB,
            chosenCandidate.formattedReleaseDate,
            chosenCandidate.description,
            chosenCandidate.imageUrl,
            chosenCandidate.apkDownloadUrl,
          )
        }
      } else {
        withContext(Dispatchers.Main) {
          onSuccess(currentVersion, false, emptyList(), "", "", null, null, null)
        }
      }
    } catch (e: Exception) {
      Log.e("UpdateCheck", "Error checking for updates: ${e.message}", e)
      withContext(Dispatchers.Main) { onError() }
    }
  }
}

const val KEY_LAST_SEEN_CHANGELOG_VERSION = "last_seen_changelog_version"

fun getLastSeenChangelogVersion(context: Context): String {
  val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  return sharedPrefs.getString(KEY_LAST_SEEN_CHANGELOG_VERSION, "") ?: ""
}

fun saveLastSeenChangelogVersion(context: Context, version: String) {
  val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  sharedPrefs.edit().putString(KEY_LAST_SEEN_CHANGELOG_VERSION, version).apply()
}

data class WhatsNewInfo(
  val changelog: List<ChangelogSection>,
  val description: String?,
  val versionLabel: String = "",
)

/**
 * Parses [json] into [WhatsNewInfo]. When [preferPatch] is true (user already saw the main release
 * notes and upgraded only `versionCode`), extracts the `"patch"` object instead of repeating the
 * full main release changelog.
 */
internal fun parseWhatsNewFromManifestJson(
  json: String,
  currentVersion: String,
  preferPatch: Boolean,
): WhatsNewInfo? {
  val cleanCurrent = currentVersion.removePrefix("b").removePrefix("v").trim()
  val obj = JSONObject(json)
  val tagClean =
    obj
      .optString("tag_name", obj.optString("version", ""))
      .removePrefix("b")
      .removePrefix("v")
      .trim()
  if (tagClean.isNotEmpty() && tagClean != cleanCurrent) return null

  if (preferPatch) {
    val patchObj = obj.optJSONObject("patch") ?: return null
    val patchChangelog = parseJsonChangelogList(patchObj)
    val patchDescription = patchObj.optString("description").takeIf { it.isNotBlank() }
    if (patchChangelog.isEmpty() && patchDescription.isNullOrBlank()) return null
    val patchTag = patchObj.optString("tag_name").takeIf { it.isNotBlank() } ?: "Update Kecil"
    return WhatsNewInfo(
      changelog = patchChangelog,
      description = patchDescription,
      versionLabel = "$cleanCurrent ($patchTag)",
    )
  }

  val changelogList = parseJsonChangelogList(obj)
  val description = obj.optString("description").takeIf { it.isNotBlank() }
  if (changelogList.isEmpty() && description.isNullOrBlank()) return null
  return WhatsNewInfo(
    changelog = changelogList,
    description = description,
    versionLabel = cleanCurrent,
  )
}

/**
 * URLConnection defaults both connect and read timeouts to 0 (infinite) — opening a stream without
 * setting them can hang this Dispatchers.IO call indefinitely on a stalled request.
 */
private fun openTimedStream(url: String): java.io.InputStream =
  (URL(url).openConnection() as java.net.URLConnection)
    .apply {
      connectTimeout = 15_000
      readTimeout = 15_000
    }
    .getInputStream()

private fun parseJsonChangelogList(obj: JSONObject): List<ChangelogSection> {
  val changelogList = mutableListOf<ChangelogSection>()
  val changelogArray = obj.optJSONArray("changelog")
  if (changelogArray != null) {
    for (j in 0 until changelogArray.length()) {
      val sectionObj = changelogArray.getJSONObject(j)
      val title = sectionObj.getString("title")
      val itemsArray = sectionObj.getJSONArray("items")
      val itemsList = mutableListOf<String>()
      for (k in 0 until itemsArray.length()) {
        itemsList.add(itemsArray.getString(k))
      }
      changelogList.add(ChangelogSection(title, itemsList))
    }
  } else {
    val body = obj.optString("body", "")
    if (body.isNotEmpty()) {
      val (_, parsedSections) = parseMarkdownToSections(body)
      changelogList.addAll(parsedSections)
    }
  }
  return changelogList
}

/**
 * Looks up the release changelog for [currentVersion].
 * 1. Prioritizes live dynamic changelog from Web Manifest (sonance-web.vercel.app/latest.json) so
 *    changelog can be updated over-the-air instantly without rebuilding the APK.
 * 2. Fallbacks to local bundled assets/changelog.json (offline fallback).
 * 3. Fallbacks to GitHub Releases API.
 */
suspend fun fetchChangelogForVersion(
  context: Context,
  currentVersion: String,
  preferPatch: Boolean = false,
): WhatsNewInfo? =
  withContext(Dispatchers.IO) {
    val cleanCurrent = currentVersion.removePrefix("b").removePrefix("v").trim()

    // 1. Prioritas Utama: Ambil dari Web Manifest (sonance-web.vercel.app/latest.json)
    // Memungkinkan changelog di-update live kapan saja tanpa harus build ulang APK!
    try {
      val conn =
        (URL("https://sonance-web.vercel.app/latest.json").openConnection()
            as java.net.HttpURLConnection)
          .apply {
            connectTimeout = 5000
            readTimeout = 5000
            setRequestProperty("User-Agent", "Sonance-Android/${BuildConfig.VERSION_NAME}")
          }
      if (conn.responseCode == 200) {
        val jsonStr = conn.inputStream.bufferedReader().use { it.readText() }
        parseWhatsNewFromManifestJson(jsonStr, currentVersion, preferPatch)?.let {
          return@withContext it
        }
      }
    } catch (e: Exception) {
      Log.d("WhatsNew", "Web manifest fetch failed, falling back to local asset: ${e.message}")
    }

    // 2. Cadangan Offline: Baca dari file asset internal aplikasi (assets/changelog.json)
    try {
      val assetStream = context.assets.open("changelog.json")
      val jsonStr = assetStream.bufferedReader().use { it.readText() }
      parseWhatsNewFromManifestJson(jsonStr, currentVersion, preferPatch)?.let {
        return@withContext it
      }
    } catch (e: Exception) {
      Log.d("WhatsNew", "Local asset changelog not available: ${e.message}")
    }

    if (preferPatch) return@withContext null

    // 3. Fallback ke GitHub Releases API (main release notes)
    try {
      val releasesJson =
        openTimedStream("https://api.github.com/repos/Vexxxz/Sonance/releases")
          .bufferedReader()
          .use { it.readText() }
      val releases = JSONArray(releasesJson)

      var matchedRelease: JSONObject? = null
      for (i in 0 until releases.length()) {
        val release = releases.getJSONObject(i)
        val tagClean = release.getString("tag_name").removePrefix("b").removePrefix("v").trim()
        if (tagClean == cleanCurrent) {
          matchedRelease = release
          break
        }
      }
      val release = matchedRelease ?: return@withContext null
      val tag = release.getString("tag_name")

      val changelogList = mutableListOf<ChangelogSection>()
      var description: String? = null
      try {
        val changelogJson =
          openTimedStream("https://github.com/Vexxxz/Sonance/releases/download/$tag/changelog.json")
            .bufferedReader()
            .use { it.readText() }
        val changelogData = JSONObject(changelogJson)
        description = changelogData.optString("description").takeIf { it.isNotEmpty() }
        val changelogArray = changelogData.getJSONArray("changelog")
        for (j in 0 until changelogArray.length()) {
          val sectionObj = changelogArray.getJSONObject(j)
          val title = sectionObj.getString("title")
          val itemsArray = sectionObj.getJSONArray("items")
          val itemsList = mutableListOf<String>()
          for (k in 0 until itemsArray.length()) {
            itemsList.add(itemsArray.getString(k))
          }
          changelogList.add(ChangelogSection(title, itemsList))
        }
      } catch (e: Exception) {
        var body = release.optString("body", "")
        val imageRegex = Regex("!\\[(.*?)\\]\\((.*?)\\)")
        imageRegex.find(body)?.let { match -> body = body.replace(match.value, "").trim() }
        val (parsedDesc, parsedSections) = parseMarkdownToSections(body)
        description = parsedDesc ?: body.takeIf { parsedSections.isEmpty() }
        changelogList.addAll(parsedSections)
      }

      if (changelogList.isEmpty() && description.isNullOrBlank()) return@withContext null
      WhatsNewInfo(changelogList, description)
    } catch (e: Exception) {
      Log.e("WhatsNew", "Failed to fetch changelog for version $currentVersion: ${e.message}", e)
      null
    }
  }

suspend fun fetchChangelogForVersion(currentVersion: String): WhatsNewInfo? = null

@Composable
fun WhatsNewDialog(
  version: String,
  info: WhatsNewInfo,
  onDismiss: () -> Unit,
) {
  vex.sonance.app.system.component.WhatsNewChangelogDialog(
    version = version,
    changelog = info.changelog,
    description = info.description,
    onDismiss = onDismiss,
  )
}

fun String.extractUrls(): List<Pair<IntRange, String>> {
  val urlPattern =
    Pattern.compile("(?:^|[\\s])((https?://|www\\.|pic\\.)[\\w-]+(\\.[\\w-]+)+([/?].*)?)")
  val matcher = urlPattern.matcher(this)
  val urlList = mutableListOf<Pair<IntRange, String>>()

  while (matcher.find()) {
    val url = matcher.group(1)?.trim() ?: continue
    val range = IntRange(matcher.start(1), matcher.end(1) - 1)

    val fullUrl = if (url.startsWith("http")) url else "https://$url"
    urlList.add(range to fullUrl)
  }

  return urlList
}

const val UPDATE_DOWNLOAD_WORK_NAME = "update_download"

/** Enqueues an in-app WorkManager download for [apkUrl] with foreground notification progress. */
fun enqueueUpdateDownload(context: Context, apkUrl: String, version: String, fileSize: String) {
  DownloadNotificationManager.initialize(context.applicationContext ?: context)
  val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
  val downloadRequest =
    OneTimeWorkRequestBuilder<UpdateDownloadWorker>()
      .setInputData(
        workDataOf(
          "apk_url" to apkUrl,
          "version" to version,
          "file_size" to fileSize,
        )
      )
      .setConstraints(constraints)
      .setBackoffCriteria(
        BackoffPolicy.EXPONENTIAL,
        10,
        java.util.concurrent.TimeUnit.SECONDS,
      )
      .addTag(UPDATE_DOWNLOAD_WORK_NAME)
      .build()
  WorkManager.getInstance(context)
    .enqueueUniqueWork(UPDATE_DOWNLOAD_WORK_NAME, ExistingWorkPolicy.REPLACE, downloadRequest)
}

/** Cancels any active in-app APK update download and clears its ongoing notification. */
fun cancelUpdateDownload(context: Context) {
  WorkManager.getInstance(context).cancelUniqueWork(UPDATE_DOWNLOAD_WORK_NAME)
  DownloadNotificationManager.cancelNotification()
}

/** Computes a continuous 0f..1f progress fraction from byte counters when known, or `-1f` when indeterminate. */
fun resolveExactProgress(progress: Float, downloadedBytes: Long, totalBytes: Long): Float {
  if (totalBytes > 0L && downloadedBytes >= 0L) {
    return (downloadedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)
  }
  return if (progress >= 0f) progress.coerceIn(0f, 1f) else -1f
}

/** Rounds a 0f..1f fraction to an integer 0..100 percentage without float floor drift. */
fun progressToPercent(progress: Float): Int =
  (progress.coerceIn(0f, 1f) * 100f).roundToInt().coerceIn(0, 100)

/** Formats downloaded/total bytes concisely (e.g. `32.4 / 76.4 MB`). */
fun formatByteProgress(downloadedBytes: Long, totalBytes: Long): String {
  if (downloadedBytes <= 0L) return ""
  val downloadedMb = String.format(java.util.Locale.US, "%.1f", downloadedBytes / (1024.0 * 1024.0))
  return if (totalBytes > 0L) {
    val totalMb = String.format(java.util.Locale.US, "%.1f", totalBytes / (1024.0 * 1024.0))
    "$downloadedMb / $totalMb MB"
  } else {
    "$downloadedMb MB"
  }
}

/** Checks unknown-sources install permission on Android O+ and opens the system APK installer. */
fun launchApkInstaller(context: Context, file: File) {
  if (!file.exists()) {
    Toast.makeText(context, context.getString(R.string.download_failed), Toast.LENGTH_SHORT).show()
    return
  }
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    val canInstallPackages =
      runCatching { context.packageManager.canRequestPackageInstalls() }.getOrElse { error ->
        Log.w("SonanceUpdater", "canRequestPackageInstalls check failed", error)
        Toast.makeText(
          context,
          "Izin pasang paket tidak tersedia di build ini; buka APK dari browser/File Manager",
          Toast.LENGTH_LONG,
        ).show()
        return
      }
    if (!canInstallPackages) {
      runCatching {
        val permIntent =
          Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
        context.startActivity(permIntent)
        Toast.makeText(
          context,
          "Izinkan pemasangan aplikasi dari sumber ini lalu ketuk Pasang lagi",
          Toast.LENGTH_LONG,
        ).show()
      }.onFailure { error ->
        Toast.makeText(context, "Gagal membuka izin pasang: ${error.message}", Toast.LENGTH_SHORT).show()
      }
      return
    }
  }
  runCatching {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
    val installIntent =
      Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
      }
    ContextCompat.startActivity(context, installIntent, null)
  }.onFailure { error ->
    Toast.makeText(context, "Gagal membuka APK: ${error.message}", Toast.LENGTH_SHORT).show()
  }
}
