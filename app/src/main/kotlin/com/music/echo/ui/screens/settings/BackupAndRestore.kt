package echo.music.iad1tya.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.sp
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.SonanceCard
import echo.music.iad1tya.ui.component.SonanceDivider
import echo.music.iad1tya.ui.component.SonanceNavRow
import echo.music.iad1tya.ui.component.SonanceSectionHeader
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.theme.SonanceColors
import echo.music.iad1tya.ui.component.Material3SettingsGroup
import echo.music.iad1tya.ui.component.Material3SettingsItem
import echo.music.iad1tya.ui.menu.AddToPlaylistDialogOnline
import echo.music.iad1tya.ui.menu.CsvColumnMappingDialog
import echo.music.iad1tya.ui.menu.CsvImportProgressDialog
import echo.music.iad1tya.ui.menu.LoadingScreen
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.launchSafely
import echo.music.iad1tya.viewmodels.BackupRestoreViewModel
import echo.music.iad1tya.viewmodels.ConvertedSongLog
import echo.music.iad1tya.viewmodels.CsvImportState
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class BackupSubScreen {
  MAIN,
  IMPORT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupAndRestore(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  viewModel: BackupRestoreViewModel = hiltViewModel(),
  highlightKey: String? = null,
) {
  var importedTitle by remember { mutableStateOf("") }
  val importedSongs = remember { mutableStateListOf<Song>() }
  var showChoosePlaylistDialogOnline by rememberSaveable { mutableStateOf(false) }

  var isProgressStarted by rememberSaveable { mutableStateOf(false) }

  var progressPercentage by rememberSaveable { mutableIntStateOf(0) }

  var csvImportState by remember { mutableStateOf<CsvImportState?>(null) }
  var showCsvColumnMapping by rememberSaveable { mutableStateOf(false) }
  var showCsvImportProgress by rememberSaveable { mutableStateOf(false) }
  var csvImportProgress by rememberSaveable { mutableIntStateOf(0) }
  val csvRecentLogs = remember { mutableStateListOf<ConvertedSongLog>() }
  var pendingCsvUri by remember { mutableStateOf<android.net.Uri?>(null) }

  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  val backupLauncher =
    rememberLauncherForActivityResult(
      ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
      if (uri != null) {
        coroutineScope.launch { viewModel.backup(context, uri) }
      }
    }
  val restoreLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        coroutineScope.launch { viewModel.restore(context, uri) }
      }
    }
  val importPlaylistFromCsv =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri == null) return@rememberLauncherForActivityResult
      pendingCsvUri = uri
      coroutineScope.launch {
        val previewState = viewModel.previewCsvFile(context, uri)
        csvImportState = previewState
        showCsvColumnMapping = true
      }
    }
  val importM3uLauncherOnline =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri == null) return@rememberLauncherForActivityResult
      coroutineScope.launch {
        val result = viewModel.loadM3UOnline(context, uri)
        importedSongs.clear()
        importedSongs.addAll(result)

        if (importedSongs.isNotEmpty()) {
          showChoosePlaylistDialogOnline = true
        }
      }
    }

  val scrollState = rememberScrollState()
  val palette = LocalSonancePalette.current

  androidx.compose.material3.Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = palette.background,
    contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(R.string.backup_restore),
            style = MaterialTheme.typography.titleLarge.copy(
              fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
              letterSpacing = 0.5.sp
            ),
            color = palette.textHigh
          )
        },
        navigationIcon = {
          IconButton(
            onClick = navController::navigateUp,
            onLongClick = navController::backToMain,
          ) {
            Icon(
              painter = painterResource(R.drawable.arrow_back),
              contentDescription = "Kembali",
              tint = palette.textHigh
            )
          }
        },
        colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
          containerColor = palette.background,
          scrolledContainerColor = palette.surface,
        ),
        scrollBehavior = scrollBehavior
      )
    }
  ) { paddingValues ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(
          LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal)
        )
        .verticalScroll(scrollState)
        .padding(
          start = 16.dp,
          top = paddingValues.calculateTopPadding() + 8.dp,
          end = 16.dp,
          bottom = 48.dp
        ),
      verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)
    ) {
      SonanceSectionHeader("Pencadangan Data")
      SonanceCard {
        SonanceNavRow(
          icon = painterResource(R.drawable.backup),
          title = "Cadangkan Data Lokal",
          subtitle = "Buat arsip cadangan zip dari pustaka musik dan preferensi",
          onClick = {
            val formatter = DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
            backupLauncher.launchSafely(
              "${context.getString(R.string.app_name)}_${LocalDateTime.now().format(formatter)}.backup",
              context
            )
          }
        )
      }

      SonanceSectionHeader("Pemulihan dan Impor Data")
      SonanceCard {
        SonanceNavRow(
          icon = painterResource(R.drawable.restore),
          title = "Pulihkan dari File Lokal",
          subtitle = "Pulihkan pustaka dari berkas cadangan .backup",
          onClick = {
            restoreLauncher.launchSafely(arrayOf("application/octet-stream"), context)
          }
        )
        SonanceDivider()
        SonanceNavRow(
          icon = painterResource(R.drawable.playlist_add),
          title = "Impor Playlist M3U",
          subtitle = "Muat daftar putar dari berkas format .m3u",
          onClick = {
            importM3uLauncherOnline.launchSafely(arrayOf("audio/*"), context)
          }
        )
        SonanceDivider()
        SonanceNavRow(
          icon = painterResource(R.drawable.playlist_add),
          title = "Impor Playlist CSV",
          subtitle = "Petakan kolom dan impor berkas daftar putar .csv",
          onClick = {
            importPlaylistFromCsv.launchSafely(
              arrayOf(
                "text/csv",
                "text/comma-separated-values",
                "application/csv",
                "text/plain"
              ),
              context
            )
          }
        )
        SonanceDivider()
        SonanceNavRow(
          icon = painterResource(R.drawable.ic_spotify),
          title = "Impor dari Spotify",
          subtitle = stringResource(R.string.spotify_import_desc),
          onClick = { navController.navigate("settings/spotify_import") }
        )
      }

      Spacer(
        Modifier.windowInsetsPadding(
          LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom)
        )
      )
    }
  }

  AddToPlaylistDialogOnline(
    isVisible = showChoosePlaylistDialogOnline,
    allowSyncing = false,
    initialTextFieldValue = importedTitle,
    songs = importedSongs,
    onDismiss = { showChoosePlaylistDialogOnline = false },
    onProgressStart = { newVal -> isProgressStarted = newVal },
    onPercentageChange = { newPercentage -> progressPercentage = newPercentage }
  )

  LaunchedEffect(progressPercentage, isProgressStarted) {
    if (isProgressStarted && progressPercentage == 99) {
      delay(10000)
      if (progressPercentage == 99) {
        isProgressStarted = false
        progressPercentage = 0
      }
    }
  }

  LoadingScreen(
    isVisible = isProgressStarted,
    value = progressPercentage,
  )

  csvImportState?.let { state ->
    CsvColumnMappingDialog(
      isVisible = showCsvColumnMapping,
      csvState = state,
      onDismiss = {
        showCsvColumnMapping = false
        csvImportState = null
      },
      onConfirm = { mappingState ->
        showCsvColumnMapping = false
        csvImportState = mappingState
        pendingCsvUri?.let { uri ->
          showCsvImportProgress = true
          coroutineScope.launch(Dispatchers.Default) {
            val result =
              viewModel.importPlaylistFromCsv(
                context,
                uri,
                mappingState,
                onProgress = { progress -> csvImportProgress = progress },
                onLogUpdate = { logs ->
                  csvRecentLogs.clear()
                  csvRecentLogs.addAll(logs)
                },
              )
            importedSongs.clear()
            importedSongs.addAll(result)
            if (result.isNotEmpty()) {
              showCsvImportProgress = false
              csvImportProgress = 0
              csvRecentLogs.clear()
              showChoosePlaylistDialogOnline = true
            }
          }
        }
      },
    )
  }

  CsvImportProgressDialog(
    isVisible = showCsvImportProgress,
    progress = csvImportProgress,
    recentLogs = csvRecentLogs.toList(),
    onDismiss = {},
  )
}
