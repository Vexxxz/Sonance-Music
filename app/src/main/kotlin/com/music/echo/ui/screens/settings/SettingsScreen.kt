package echo.music.iad1tya.ui.screens.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.SonanceCard
import echo.music.iad1tya.ui.component.SonanceDivider
import echo.music.iad1tya.ui.component.SonanceNavRow
import echo.music.iad1tya.ui.component.SonanceSectionHeader
import echo.music.iad1tya.ui.component.reactiveTouchLoop
import echo.music.iad1tya.ui.screens.Screens
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.theme.SonanceColors
import echo.music.iad1tya.ui.theme.ThematicBackgroundWatermark
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.constants.AudioQuality
import echo.music.iad1tya.constants.AudioQualityKey
import echo.music.iad1tya.constants.EnableBitPerfectUsbDacKey
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  highlightKey: String? = null
) {
  val context = LocalContext.current
  val palette = LocalSonancePalette.current
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var isSearchExpanded by rememberSaveable { mutableStateOf(false) }
  val searchLower = searchQuery.lowercase()

  val scrollState = rememberScrollState()

  val (audioQuality) = rememberEnumPreference(AudioQualityKey, defaultValue = AudioQuality.AUTO)
  val (bitPerfectDac) = rememberPreference(EnableBitPerfectUsbDacKey, defaultValue = false)
  val isLosslessActive = audioQuality == AudioQuality.HIGH || audioQuality == AudioQuality.LOSSLESS || bitPerfectDac

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = palette.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(R.string.settings),
            style = MaterialTheme.typography.titleLarge.copy(
              fontWeight = FontWeight.Bold,
              letterSpacing = 0.5.sp
            ),
            color = palette.textHigh
          )
        },
        navigationIcon = {
          IconButton(onClick = navController::navigateUp, onLongClick = navController::backToMain) {
            Icon(
              painter = painterResource(R.drawable.arrow_back),
              contentDescription = "Back",
              tint = palette.textHigh
            )
          }
        },
        actions = {
          IconButton(onClick = {
            isSearchExpanded = !isSearchExpanded
            if (!isSearchExpanded) searchQuery = ""
          }) {
            Icon(
              imageVector = if (isSearchExpanded) Icons.Rounded.Clear else Icons.Rounded.Search,
              contentDescription = "Search",
              tint = if (isSearchExpanded) palette.accent else palette.textHigh
            )
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = palette.background,
          scrolledContainerColor = palette.surface
        ),
        scrollBehavior = scrollBehavior
      )
    }
  ) { paddingValues ->
    Box(modifier = Modifier.fillMaxSize()) {
      ThematicBackgroundWatermark(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .size(width = 280.dp, height = 220.dp)
          .padding(top = paddingValues.calculateTopPadding())
      )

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
        verticalArrangement = Arrangement.spacedBy(16.dp)
      ) {
      // Expandable Sleek Search Field
      AnimatedVisibility(
        visible = isSearchExpanded,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
      ) {
        TextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = {
            Text(
              text = stringResource(R.string.search_settings),
              style = MaterialTheme.typography.bodyMedium,
              color = palette.textLow
            )
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = null,
              tint = palette.accent
            )
          },
          trailingIcon = {
            if (searchQuery.isNotEmpty()) {
              IconButton(onClick = { searchQuery = "" }) {
                Icon(
                  imageVector = Icons.Rounded.Clear,
                  contentDescription = "Clear",
                  tint = palette.textLow
                )
              }
            }
          },
          shape = RoundedCornerShape(16.dp),
          colors = TextFieldDefaults.colors(
            focusedContainerColor = palette.surface,
            unfocusedContainerColor = palette.surface,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            focusedTextColor = palette.textHigh,
            unfocusedTextColor = palette.textHigh
          ),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.borderHighlight, RoundedCornerShape(16.dp))
        )
      }

      // Search Mode Results
      if (searchQuery.isNotBlank()) {
        val subSettings = getAllSearchableSettings()
        val matched = subSettings.filter {
          it.title.lowercase().contains(searchLower) ||
            (it.description?.lowercase()?.contains(searchLower) == true)
        }

        if (matched.isEmpty()) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 40.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = "Tidak ada pengaturan yang cocok dengan \"$searchQuery\"",
              style = MaterialTheme.typography.bodyMedium,
              color = palette.textLow,
              textAlign = TextAlign.Center
            )
          }
        } else {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = palette.card,
            border = androidx.compose.foundation.BorderStroke(1.dp, palette.border)
          ) {
            Column {
              matched.forEachIndexed { index, setting ->
                SonanceNavRow(
                  icon = painterResource(R.drawable.search),
                  title = setting.title,
                  subtitle = setting.description ?: setting.category,
                  value = setting.category,
                  onClick = {
                    val encodedTitle = Uri.encode(setting.title)
                    val finalRoute =
                      if (setting.route.contains("?")) "${setting.route}&highlightKey=$encodedTitle"
                      else "${setting.route}?highlightKey=$encodedTitle"
                    navController.navigate(finalRoute)
                  }
                )
                if (index < matched.lastIndex) {
                  SonanceDivider()
                }
              }
            }
          }
        }
      } else {
        // Normal Mode: Flagship Sonance Audio Command Center

        // 1. Hero Audio Command Center
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(22.dp),
          color = palette.card,
          border = BorderStroke(1.dp, palette.border)
        ) {
          Column(modifier = Modifier.padding(18.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Box(
                  modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.accent.copy(alpha = 0.12f))
                    .border(1.dp, palette.accent.copy(alpha = 0.3f), RoundedCornerShape(10.dp)),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(
                    painter = painterResource(R.drawable.equalizer),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp)
                  )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Tata Suara",
                    style = MaterialTheme.typography.titleMedium.copy(
                      fontWeight = FontWeight.Bold,
                      fontSize = 16.sp
                    ),
                    color = palette.textHigh,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(
                    text = "Bit-Exact Output • 24-bit Lossless Engine",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = palette.textLow,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }

              if (isLosslessActive) {
                Spacer(Modifier.width(8.dp))

                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color = palette.accent.copy(alpha = 0.15f),
                  border = BorderStroke(0.5.dp, palette.accent.copy(alpha = 0.4f))
                ) {
                  Text(
                    text = "LOSSLESS",
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontSize = 9.sp,
                      fontWeight = FontWeight.Bold
                    ),
                    color = palette.accent,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                  )
                }
              }
            }

            Spacer(Modifier.height(16.dp))

            // 2x2 Tactile Studio Grid
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              StudioConsoleTile(
                modifier = Modifier.weight(1f),
                icon = painterResource(R.drawable.volume_up),
                title = "Pemutar & Audio",
                subtitle = "Transmisi Bitrate",
                onClick = { navController.navigate("settings/player") }
              )
              StudioConsoleTile(
                modifier = Modifier.weight(1f),
                icon = painterResource(R.drawable.echoequlizer),
                title = "Equalizer DSP",
                subtitle = "10-Band Tuning",
                onClick = { navController.navigate("settings/equalizer") }
              )
            }

            Spacer(Modifier.height(8.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              StudioConsoleTile(
                modifier = Modifier.weight(1f),
                icon = painterResource(R.drawable.extension),
                title = "Ekstensi Audio",
                subtitle = "Server Kustom FLAC",
                onClick = { navController.navigate("settings/extensions") }
              )
              StudioConsoleTile(
                modifier = Modifier.weight(1f),
                icon = painterResource(R.drawable.group),
                title = "Dengar Bersama",
                subtitle = "Sesi Sinkronisasi",
                onClick = { navController.navigate(Screens.ListenTogether.route) }
              )
            }
          }
        }

        // 2. Visual & Listening Memories (2-Tile Split Bento)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          StudioFeatureCard(
            modifier = Modifier.weight(1f),
            icon = painterResource(R.drawable.palette),
            title = stringResource(R.string.appearance),
            subtitle = "Tema & Palet UI",
            accentColor = palette.accent,
            onClick = { navController.navigate("settings/appearance") }
          )
          StudioFeatureCard(
            modifier = Modifier.weight(1f),
            icon = painterResource(R.drawable.ic_echo_wrapped),
            title = stringResource(R.string.sonance_rewind),
            subtitle = "Kilas Balik Musik",
            accentColor = SonanceColors.AuraAmber,
            onClick = { navController.navigate("wrapped") }
          )
        }

        // 3. Statistik Mendengarkan Card
        SonanceCard {
          SonanceNavRow(
            icon = painterResource(R.drawable.history),
            title = stringResource(R.string.listening_summary),
            subtitle = "Waktu putar, artis favorit & analitik lokal",
            onClick = { navController.navigate("settings/listening_summary") }
          )
        }

        // 4. Konten & Data
        SonanceSectionHeader(title = "Konten & Data")
        SonanceCard {
          SonanceNavRow(
            icon = painterResource(R.drawable.account),
            title = stringResource(R.string.account),
            subtitle = stringResource(R.string.setting_desc_account),
            onClick = { navController.navigate("settings/account") }
          )
          SonanceDivider()
          SonanceNavRow(
            icon = painterResource(R.drawable.language),
            title = stringResource(R.string.content),
            subtitle = stringResource(R.string.setting_desc_content),
            onClick = { navController.navigate("settings/content") }
          )
          SonanceDivider()
          SonanceNavRow(
            icon = painterResource(R.drawable.storage),
            title = stringResource(R.string.storage),
            subtitle = stringResource(R.string.setting_desc_storage),
            onClick = { navController.navigate("settings/storage") }
          )
          SonanceDivider()
          SonanceNavRow(
            icon = painterResource(R.drawable.restore),
            title = stringResource(R.string.backup_restore),
            subtitle = stringResource(R.string.setting_desc_backup),
            onClick = { navController.navigate("settings/backup_restore") }
          )
        }

        // 5. Sistem & Info
        SonanceSectionHeader(title = "Sistem & Info")
        SonanceCard {
          SonanceNavRow(
            icon = painterResource(R.drawable.update),
            title = stringResource(R.string.system_update),
            subtitle = stringResource(R.string.setting_desc_update),
            onClick = { navController.navigate("settings/update") }
          )
          SonanceDivider()
          SonanceNavRow(
            icon = painterResource(R.drawable.security),
            title = stringResource(R.string.privacy),
            subtitle = stringResource(R.string.setting_desc_privacy),
            onClick = { navController.navigate("settings/privacy") }
          )

          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SonanceDivider()
            SonanceNavRow(
              icon = painterResource(R.drawable.link),
              title = stringResource(R.string.supported_links),
              subtitle = stringResource(R.string.supported_links_desc),
              onClick = {
                try {
                  val intent = Intent(
                    Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS,
                    Uri.parse("package:${context.packageName}")
                  ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                  context.startActivity(intent)
                } catch (e: Exception) {
                  Toast.makeText(context, "Tidak dapat membuka pengaturan tautan", Toast.LENGTH_SHORT).show()
                }
              }
            )
          }

          SonanceDivider()
          SonanceNavRow(
            icon = painterResource(R.drawable.info),
            title = stringResource(R.string.about),
            subtitle = stringResource(R.string.setting_desc_about),
            onClick = { navController.navigate("settings/about") }
          )
        }
      }

      Spacer(Modifier.height(32.dp))
    }
  }
}
}

@Composable
private fun StudioConsoleTile(
  modifier: Modifier = Modifier,
  icon: Painter,
  title: String,
  subtitle: String,
  onClick: () -> Unit
) {
  val palette = LocalSonancePalette.current
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(14.dp))
      .background(palette.surface)
      .border(0.5.dp, palette.border, RoundedCornerShape(14.dp))
      .clickable(onClick = onClick)
      .padding(12.dp)
  ) {
    Column {
      Icon(
        painter = icon,
        contentDescription = null,
        tint = palette.textHigh,
        modifier = Modifier.size(20.dp)
      )
      Spacer(Modifier.height(10.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
        color = palette.textHigh,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Spacer(Modifier.height(1.dp))
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
        color = palette.textLow,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun StudioFeatureCard(
  modifier: Modifier = Modifier,
  icon: Painter,
  title: String,
  subtitle: String,
  accentColor: Color,
  onClick: () -> Unit
) {
  val palette = LocalSonancePalette.current
  Surface(
    modifier = modifier
      .clip(RoundedCornerShape(18.dp))
      .clickable(onClick = onClick),
    shape = RoundedCornerShape(18.dp),
    color = palette.card,
    border = BorderStroke(1.dp, palette.border)
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Box(
        modifier = Modifier
          .size(36.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(accentColor.copy(alpha = 0.12f))
          .border(1.dp, accentColor.copy(alpha = 0.3f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          painter = icon,
          contentDescription = null,
          tint = accentColor,
          modifier = Modifier.size(18.dp)
        )
      }
      Spacer(Modifier.height(14.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp),
        color = palette.textHigh,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Spacer(Modifier.height(2.dp))
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
        color = palette.textLow,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}
