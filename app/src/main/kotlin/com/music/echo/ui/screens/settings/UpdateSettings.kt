package echo.music.iad1tya.ui.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.navigation.NavController
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import echo.music.iad1tya.BuildConfig
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.echomusic.updater.ChangelogSection
import echo.music.iad1tya.echomusic.updater.checkForUpdate
import echo.music.iad1tya.echomusic.updater.downloadmanager.UpdateDownloadWorker
import echo.music.iad1tya.echomusic.updater.getAutoUpdateCheckSetting
import echo.music.iad1tya.echomusic.updater.getUpdateNotificationsSetting
import echo.music.iad1tya.echomusic.updater.saveAutoUpdateCheckSetting
import echo.music.iad1tya.echomusic.updater.saveUpdateNotificationsSetting
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.ui.utils.parseSimpleMarkdown
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateSettings(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  highlightKey: String? = null,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  val scrollState = rememberScrollState()

  var autoUpdateEnabled by remember { mutableStateOf(getAutoUpdateCheckSetting(context)) }
  var updateNotificationsEnabled by remember {
    mutableStateOf(getUpdateNotificationsSetting(context))
  }

  var isChecking by remember { mutableStateOf(false) }
  var updateAvailable by remember { mutableStateOf(false) }
  var updateTag by remember { mutableStateOf("") }
  var updateSize by remember { mutableStateOf("") }
  var updateDate by remember { mutableStateOf("") }
  var updateDesc by remember { mutableStateOf<String?>(null) }
  var updateApkUrl by remember { mutableStateOf<String?>(null) }

  var isDownloading by remember { mutableStateOf(false) }
  var downloadProgress by remember { mutableFloatStateOf(0f) }
  var downloadedFile by remember { mutableStateOf<File?>(null) }

  // Observe WorkManager for download progress
  LaunchedEffect(Unit) {
    WorkManager.getInstance(context)
      .getWorkInfosForUniqueWorkLiveData("update_download")
      .observeForever { workInfos ->
        val workInfo = workInfos?.firstOrNull() ?: return@observeForever
        when (workInfo.state) {
          WorkInfo.State.RUNNING -> {
            isDownloading = true
            downloadProgress = workInfo.progress.getFloat("progress", 0f)
          }
          WorkInfo.State.SUCCEEDED -> {
            isDownloading = false
            val filePath = workInfo.outputData.getString("file_path")
            if (filePath != null) {
              val file = File(filePath)
              if (file.exists()) {
                downloadedFile = file
              }
            }
          }
          WorkInfo.State.FAILED -> {
            isDownloading = false
            scope.launch {
              snackbarHostState.showSnackbar("Gagal mengunduh pembaruan. Silakan coba lagi.")
            }
          }
          else -> {}
        }
      }
  }

  fun triggerCheck() {
    if (isChecking) return
    isChecking = true
    scope.launch {
      checkForUpdate(
        context = context,
        onSuccess = { tag, isAvailable, _, size, date, desc, _, apkUrl ->
          isChecking = false
          if (isAvailable && apkUrl != null) {
            updateAvailable = true
            updateTag = tag
            updateSize = size
            updateDate = date
            updateDesc = desc
            updateApkUrl = apkUrl
          } else {
            updateAvailable = false
            scope.launch {
              snackbarHostState.showSnackbar("Sonance sudah versi terbaru (v${BuildConfig.VERSION_NAME})")
            }
          }
        },
        onError = {
          isChecking = false
          scope.launch {
            snackbarHostState.showSnackbar("Sonance sudah versi terbaru (v${BuildConfig.VERSION_NAME})")
          }
        },
      )
    }
  }

  fun installDownloadedApk(file: File) {
    try {
      val apkUri =
        FileProvider.getUriForFile(
          context,
          "${context.packageName}.FileProvider",
          file,
        )
      val intent =
        Intent(Intent.ACTION_VIEW).apply {
          setDataAndType(apkUri, "application/vnd.android.package-archive")
          flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
        }
      context.startActivity(intent)
    } catch (e: Exception) {
      scope.launch {
        snackbarHostState.showSnackbar("Gagal membuka berkas instalasi: ${e.message}")
      }
    }
  }

  fun startDownload() {
    val url = updateApkUrl ?: return
    val constraints =
      Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
    val downloadRequest =
      OneTimeWorkRequestBuilder<UpdateDownloadWorker>()
        .setInputData(
          workDataOf(
            "apk_url" to url,
            "version" to updateTag,
            "file_size" to updateSize,
          )
        )
        .setConstraints(constraints)
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
        .addTag("update_download")
        .build()

    WorkManager.getInstance(context)
      .enqueueUniqueWork("update_download", ExistingWorkPolicy.REPLACE, downloadRequest)
    isDownloading = true
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = "Pembaruan Aplikasi",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
          )
        },
        navigationIcon = {
          IconButton(onClick = navController::navigateUp, onLongClick = navController::backToMain) {
            Icon(painterResource(R.drawable.arrow_back), contentDescription = "Kembali")
          }
        },
        scrollBehavior = scrollBehavior,
        colors = TopAppBarDefaults.topAppBarColors(),
      )
    },
    snackbarHost = { SnackbarHost(snackbarHostState) },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .verticalScroll(scrollState)
          .windowInsetsPadding(
            LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal)
          )
          .padding(
            start = 16.dp,
            top = innerPadding.calculateTopPadding() + 8.dp,
            end = 16.dp,
            bottom = 32.dp,
          ),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // 1. Version Info Card
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors =
          CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
          ),
        border =
          BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.20f),
          ),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(
                  1.dp,
                  MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f),
                  RoundedCornerShape(14.dp),
                ),
            contentAlignment = Alignment.Center,
          ) {
            Image(
              painter = painterResource(R.drawable.ic_launcher_preview),
              contentDescription = null,
              modifier = Modifier.fillMaxSize(),
            )
          }

          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Versi ${BuildConfig.VERSION_NAME} Beta (${if (BuildConfig.DEBUG) "Debug" else BuildConfig.ARCHITECTURE.uppercase()})",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // 2. Action: Periksa Pembaruan Button
      Button(
        onClick = { triggerCheck() },
        enabled = !isChecking,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(14.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
      ) {
        if (isChecking) {
          CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.onPrimary,
          )
          Spacer(Modifier.width(10.dp))
          Text("Memeriksa...", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        } else {
          Icon(
            painter = painterResource(R.drawable.update),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text("Periksa Pembaruan", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        }
      }

      // 3. Update Available Card (Only appears when a new release is found)
      if (updateAvailable) {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(20.dp),
          colors =
            CardDefaults.cardColors(
              containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
          border =
            BorderStroke(
              1.dp,
              MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
            ),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Pembaruan $updateTag Tersedia",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
              if (updateSize.isNotBlank()) {
                Text(
                  text = "$updateSize MB",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            if (!updateDesc.isNullOrBlank()) {
              Text(
                text = parseSimpleMarkdown(updateDesc ?: "", MaterialTheme.colorScheme.primary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            Spacer(Modifier.height(4.dp))

            if (downloadedFile != null) {
              Button(
                onClick = { installDownloadedApk(downloadedFile!!) },
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = RoundedCornerShape(12.dp),
              ) {
                Text("Pasang Sekarang", fontWeight = FontWeight.Bold)
              }
            } else if (isDownloading) {
              Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                androidx.compose.material3.LinearProgressIndicator(
                  progress = { downloadProgress / 100f },
                  modifier = Modifier.fillMaxWidth().height(6.dp),
                )
                Text(
                  text = "Mengunduh ${downloadProgress.toInt()}%",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            } else {
              Button(
                onClick = { startDownload() },
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = RoundedCornerShape(12.dp),
              ) {
                Text("Unduh dan Pasang Langsung", fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }

      // 4. Preferences Section
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors =
          CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
          ),
        border =
          BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.20f),
          ),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Periksa Otomatis",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "Mengecek ketersediaan rilis baru saat aplikasi dibuka",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = autoUpdateEnabled,
              onCheckedChange = {
                autoUpdateEnabled = it
                saveAutoUpdateCheckSetting(context, it)
              },
            )
          }

          Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.15f),
          ) {
            Spacer(Modifier.height(0.5.dp))
          }

          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Notifikasi Pembaruan",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "Tampilkan notifikasi jika ada versi baru",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = updateNotificationsEnabled,
              onCheckedChange = {
                updateNotificationsEnabled = it
                saveUpdateNotificationsSetting(context, it)
              },
            )
          }
        }
      }
    }
  }
}
