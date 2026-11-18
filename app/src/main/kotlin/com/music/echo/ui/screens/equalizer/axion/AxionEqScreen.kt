package echo.music.iad1tya.ui.screens.equalizer.axion

import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import echo.music.dsp.core.models.SavedEQProfile
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.SonanceCard
import echo.music.iad1tya.ui.component.SonanceDivider
import echo.music.iad1tya.ui.component.SonanceNavRow
import echo.music.iad1tya.ui.component.SonanceSectionHeader
import echo.music.iad1tya.ui.component.SonanceSegmentedControl
import echo.music.iad1tya.ui.component.SonanceToggleRow
import echo.music.iad1tya.ui.theme.SonanceColors
import echo.music.iad1tya.ui.utils.backToMain
import kotlin.math.abs
import racra.compose.smooth_corner_rect_library.AbsoluteSmoothCornerShape

private val EQ_10_LABELS = arrayOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

data class FiveBandSpec(
  val title: String,
  val subtitle: String,
  val indices: List<Int>
)

private val FIVE_BAND_SPECS = listOf(
  FiveBandSpec("SUB", "60 Hz", listOf(0, 1)),
  FiveBandSpec("BASS", "250 Hz", listOf(2, 3)),
  FiveBandSpec("MID", "1 kHz", listOf(4, 5)),
  FiveBandSpec("PRES", "4 kHz", listOf(6, 7)),
  FiveBandSpec("AIR", "14 kHz", listOf(8, 9))
)

data class PresetProfileItem(
  val name: String,
  val category: String,
  val description: String,
  val gains: FloatArray
)

private val DOLBY_PRESETS = listOf(
  PresetProfileItem(
    name = "Dolby Open",
    category = "Dolby Atmos",
    description = "Panggung suara terbuka lebar, vokal lapang dan treble kristal",
    gains = floatArrayOf(150f, 180f, 220f, 180f, 160f, 210f, 250f, 280f, 180f, 80f)
  ),
  PresetProfileItem(
    name = "Dolby Rich",
    category = "Dolby Atmos",
    description = "Harmonik tebal, bass hangat mendalam dan instrumen berbobot",
    gains = floatArrayOf(100f, 160f, 200f, 220f, 280f, 260f, 240f, 200f, 150f, 50f)
  ),
  PresetProfileItem(
    name = "Dolby Focused",
    category = "Dolby Atmos",
    description = "Fokus vokal terdepan, artikulasi lirik jernih tanpa distorsi",
    gains = floatArrayOf(-300f, -50f, 130f, 180f, 220f, 120f, 140f, 100f, -50f, -300f)
  )
)

private val DIRAC_PRESETS = listOf(
  PresetProfileItem(
    name = "Dirac Music",
    category = "Dirac HD",
    description = "Respon linear alami dengan kedalaman instrumen otentik",
    gains = floatArrayOf(200f, 140f, 80f, 0f, 30f, 80f, 140f, 200f, 280f, 350f)
  ),
  PresetProfileItem(
    name = "Dirac Movie",
    category = "Dirac HD",
    description = "Nuansa bioskop spektakuler dengan hentakan frekuensi rendah",
    gains = floatArrayOf(300f, 250f, 150f, 0f, 70f, 120f, 180f, 250f, 320f, 400f)
  ),
  PresetProfileItem(
    name = "Dirac Game",
    category = "Dirac HD",
    description = "Pemisahan audio spasial 3D tajam untuk posisi suara presisi",
    gains = floatArrayOf(150f, 250f, 200f, 0f, 80f, 150f, 300f, 450f, 400f, 280f)
  )
)

private val ACOUSTIC_SIGNATURES = listOf(
  PresetProfileItem(
    name = "Pure Flat",
    category = "Master Reference",
    description = "Respon frekuensi 0.0 dB netral tanpa pewarnaan suara",
    gains = floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
  ),
  PresetProfileItem(
    name = "Bass Boost",
    category = "Low-End",
    description = "Penguatan sub-bass bertenaga untuk ketukan mendalam",
    gains = floatArrayOf(350f, 280f, 200f, 100f, 0f, 0f, 0f, 50f, 100f, 150f)
  ),
  PresetProfileItem(
    name = "V-Shape",
    category = "Dynamic",
    description = "Bass punchy dan treble berkilau dengan mid netral",
    gains = floatArrayOf(350f, 240f, 120f, -40f, -80f, 0f, 100f, 200f, 300f, 350f)
  ),
  PresetProfileItem(
    name = "Vocal Clarity",
    category = "Vocal",
    description = "Pengangkatan vokal dan dialog dengan reduksi dentuman",
    gains = floatArrayOf(-200f, -100f, 0f, 150f, 250f, 250f, 150f, 50f, 0f, -100f)
  ),
  PresetProfileItem(
    name = "Acoustic",
    category = "Instrument",
    description = "Keseimbangan hangat untuk instrumen akustik dan petikan senar",
    gains = floatArrayOf(150f, 120f, 80f, 50f, 80f, 100f, 120f, 150f, 120f, 80f)
  ),
  PresetProfileItem(
    name = "Electronic EDM",
    category = "Modern",
    description = "Sub-bass bertenaga dan synthesizer gemerlap",
    gains = floatArrayOf(400f, 300f, 150f, 0f, -100f, 50f, 150f, 250f, 350f, 400f)
  ),
  PresetProfileItem(
    name = "Rock Drive",
    category = "Rock",
    description = "Dorongan distorsi gitar ritmis dan hentakan drum tegas",
    gains = floatArrayOf(300f, 200f, 100f, 0f, -50f, 80f, 150f, 200f, 250f, 300f)
  ),
  PresetProfileItem(
    name = "Jazz Warmth",
    category = "Smooth",
    description = "Panggung intim dengan bass kontrabas lembut dan brass hangat",
    gains = floatArrayOf(150f, 100f, 50f, 100f, 150f, 120f, 100f, 150f, 180f, 150f)
  )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AxionEqScreen(
  onBackClick: () -> Unit,
  viewModel: AxionEqViewModel = hiltViewModel()
) {
  val enabled by viewModel.enabled.collectAsState()
  val bandGains by viewModel.bandGains.collectAsState()
  val customProfiles by viewModel.customProfiles.collectAsState()
  val isDirty by viewModel.isDirty.collectAsState()
  val context = LocalContext.current
  val playerConnection = LocalPlayerConnection.current

  // 0 = Fader Mode (Graphic EQ), 1 = Dolby & Preset Spasial Mode
  var activeTab by rememberSaveable { mutableIntStateOf(0) }
  // 0 = 5-Band Taktil, 1 = 10-Band Presisi
  var bandMode by rememberSaveable { mutableIntStateOf(0) }

  var showAutoEqSheet by remember { mutableStateOf(false) }
  var showSaveDialog by remember { mutableStateOf(false) }
  var showManageDialog by remember { mutableStateOf(false) }

  fun openSystemEqualizer() {
    playerConnection?.let { connection ->
      val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
        putExtra(AudioEffect.EXTRA_AUDIO_SESSION, connection.player.audioSessionId)
        putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
        putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
      }
      if (intent.resolveActivity(context.packageManager) != null) {
        context.startActivity(intent)
      } else {
        android.widget.Toast.makeText(context, "Panel efek audio sistem tidak tersedia di perangkat ini", android.widget.Toast.LENGTH_SHORT).show()
      }
    }
  }

  if (showAutoEqSheet) {
    AutoEqBottomSheet(
      onDismissRequest = { showAutoEqSheet = false },
      onApplyEq = { newGains ->
        viewModel.setEnabled(true)
        for (i in newGains.indices) {
          viewModel.setBandGain(i, newGains[i])
        }
      }
    )
  }

  if (showSaveDialog) {
    SavePresetDialog(
      onDismiss = { showSaveDialog = false },
      onSave = { name ->
        viewModel.saveCustomProfile(name)
        showSaveDialog = false
      }
    )
  }

  if (showManageDialog) {
    ManagePresetsDialog(
      customProfiles = customProfiles,
      onDismiss = { showManageDialog = false },
      onDeleteSelected = { ids ->
        viewModel.deleteProfiles(ids)
        showManageDialog = false
      }
    )
  }

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = SonanceColors.ObsidianBlack,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = "Equalizer Studio",
            style = MaterialTheme.typography.titleLarge.copy(
              fontWeight = FontWeight.Bold,
              letterSpacing = 0.5.sp
            ),
            color = MaterialTheme.colorScheme.onSurface
          )
        },
        navigationIcon = {
          IconButton(onClick = onBackClick, onLongClick = {}) {
            Icon(
              painter = painterResource(R.drawable.arrow_back),
              contentDescription = "Kembali",
              tint = MaterialTheme.colorScheme.onSurface
            )
          }
        },
        actions = {
          IconButton(onClick = { viewModel.reset() }) {
            Icon(
              imageVector = Icons.Rounded.Replay,
              contentDescription = "Reset",
              tint = Color(0xFF94A3B8)
            )
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = SonanceColors.ObsidianBlack,
          scrolledContainerColor = SonanceColors.ObsidianSurface,
        )
      )
    }
  ) { paddingValues ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(
          LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal)
        )
        .verticalScroll(rememberScrollState())
        .padding(
          start = 14.dp,
          top = paddingValues.calculateTopPadding() + 8.dp,
          end = 14.dp,
          bottom = 48.dp
        ),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // 1. MASTER POWER & AUTOEQ BAR
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0C0C14),
        border = BorderStroke(1.dp, Color(0xFF202030))
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Box(
                modifier = Modifier
                  .size(36.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(if (enabled) SonanceColors.AudioGreen.copy(alpha = 0.15f) else Color(0xFF161622))
                  .border(
                    1.dp,
                    if (enabled) SonanceColors.AudioGreen.copy(alpha = 0.35f) else Color(0xFF262638),
                    RoundedCornerShape(10.dp)
                  ),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  painter = painterResource(R.drawable.equalizer),
                  contentDescription = null,
                  tint = if (enabled) SonanceColors.AudioGreen else Color(0xFF64748B),
                  modifier = Modifier.size(18.dp)
                )
              }
              Spacer(Modifier.width(12.dp))
              Column {
                Text(
                  text = "Pemrosesan Equalizer DSP",
                  style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp
                  ),
                  color = Color(0xFFF1F5F9)
                )
                Text(
                  text = if (enabled) "Filter Parametrik Aktif • 32-Bit Float" else "Bypass Audio Murni (Bit-Exact)",
                  style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                  color = if (enabled) SonanceColors.AudioGreen else Color(0xFF8E8E9F)
                )
              }
            }

            Switch(
              checked = enabled,
              onCheckedChange = { viewModel.setEnabled(it) },
              colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = SonanceColors.AudioGreen,
                uncheckedThumbColor = Color(0xFF94A3B8),
                uncheckedTrackColor = Color(0xFF1E1E2C),
                uncheckedBorderColor = Color(0xFF323246)
              )
            )
          }

          Spacer(Modifier.height(10.dp))
          HorizontalDivider(thickness = 0.5.dp, color = Color(0xFF1A1A26))
          Spacer(Modifier.height(10.dp))

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { showAutoEqSheet = true },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                painter = painterResource(R.drawable.search),
                contentDescription = null,
                tint = Color(0xFF94A3B8),
                modifier = Modifier.size(16.dp)
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text = "Profil Kalibrasi AutoEq (2.500+ Headphone)",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = Color(0xFF94A3B8)
              )
            }
            Text(
              text = "Pilih ›",
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
              ),
              color = SonanceColors.AudioGreen
            )
          }
        }
      }

      // 2. DUAL SUITE SELECTOR (BAND FADER VS DOLBY & SPASIAL)
      SonanceSegmentedControl(
        options = listOf(
          0 to "Band Equalizer (5 / 10 Band)",
          1 to "Dolby & Preset Spasial"
        ),
        selected = activeTab,
        onSelect = { activeTab = it }
      )

      AnimatedContent(
        targetState = activeTab,
        transitionSpec = { fadeIn(tween(180)).togetherWith(fadeOut(tween(180))) },
        label = "suiteTab"
      ) { tab ->
        if (tab == 0) {
          // --- TAB 1: BAND EQUALIZER SUITE ---
          Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // Live Interactive Acoustic Canvas
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(20.dp),
              color = Color(0xFF090910),
              border = BorderStroke(1.dp, Color(0xFF1E1E2C))
            ) {
              Column(modifier = Modifier.padding(14.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = "RESPON FREKUENSI AKUSTIK",
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontWeight = FontWeight.Bold,
                      letterSpacing = 1.sp,
                      fontSize = 10.sp
                    ),
                    color = Color(0xFF8E8E9F)
                  )

                  // Sub-selector: 5-Band vs 10-Band
                  Row(
                    modifier = Modifier
                      .clip(RoundedCornerShape(10.dp))
                      .background(Color(0xFF14141E))
                      .border(0.5.dp, Color(0xFF26263A), RoundedCornerShape(10.dp))
                      .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                  ) {
                    listOf(0 to "5-Band Taktil", 1 to "10-Band Presisi").forEach { (m, label) ->
                      val isSelected = bandMode == m
                      Box(
                        modifier = Modifier
                          .clip(RoundedCornerShape(8.dp))
                          .background(if (isSelected) Color(0xFF242436) else Color.Transparent)
                          .clickable { bandMode = m }
                          .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                      ) {
                        Text(
                          text = label,
                          style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 10.5.sp
                          ),
                          color = if (isSelected) Color.White else Color(0xFF8E8E9F)
                        )
                      }
                    }
                  }
                }

                Spacer(Modifier.height(10.dp))

                InteractiveSonicCanvas(
                  bandGains = bandGains,
                  enabled = enabled,
                  onBandChange = { band, value -> viewModel.setBandGain(band, value) },
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                )
              }
            }

            // Fader Rack
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(20.dp),
              color = Color(0xFF0C0C14),
              border = BorderStroke(1.dp, Color(0xFF1E1E2C))
            ) {
              if (bandMode == 0) {
                // 5-Band Tactile Cards
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 14.dp),
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  FIVE_BAND_SPECS.forEach { spec ->
                    val avgGain = spec.indices.map { bandGains[it] }.average().toFloat()
                    FiveBandTactileColumn(
                      title = spec.title,
                      freq = spec.subtitle,
                      gain = avgGain,
                      enabled = enabled,
                      onGainChange = { newGain ->
                        spec.indices.forEach { idx -> viewModel.setBandGain(idx, newGain) }
                      },
                      onReset = {
                        spec.indices.forEach { idx -> viewModel.setBandGain(idx, 0f) }
                      },
                      modifier = Modifier.weight(1f)
                    )
                  }
                }
              } else {
                // 10-Band Precision Rack (All on-screen)
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 14.dp),
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  for (band in 0..9) {
                    TenBandPrecisionColumn(
                      freqLabel = EQ_10_LABELS[band],
                      gain = bandGains[band],
                      enabled = enabled,
                      onGainChange = { newGain -> viewModel.setBandGain(band, newGain) },
                      onResetGain = { viewModel.setBandGain(band, 0f) },
                      modifier = Modifier.weight(1f)
                    )
                  }
                }
              }
            }

            // Save Tuning Button (if modified)
            AnimatedVisibility(
              visible = isDirty && enabled,
              enter = fadeIn() + expandVertically(),
              exit = fadeOut() + shrinkVertically()
            ) {
              Button(
                onClick = { showSaveDialog = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                  containerColor = SonanceColors.AudioGreen,
                  contentColor = Color.Black
                )
              ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Simpan Tuning Kustom Ini", fontWeight = FontWeight.Bold)
              }
            }

            // Quick Preset Capsules
            SonanceSectionHeader("Preset Cepat")
            StudioPresetsRow(
              currentGains = bandGains,
              customProfiles = customProfiles,
              enabled = enabled,
              onApplyPreset = { gains ->
                viewModel.setEnabled(true)
                viewModel.setBandsGains(gains, fromUser = true)
              }
            )
          }
        } else {
          // --- TAB 2: DOLBY & SPATIAL SUITE ---
          Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // Launcher for Phone's Native System Dolby Atmos Panel
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(18.dp),
              color = Color(0xFF10101C),
              border = BorderStroke(1.dp, Color(0xFF25253C))
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { openSystemEqualizer() }
                  .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Box(
                  modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SonanceColors.ElectricCyan.copy(alpha = 0.15f))
                    .border(1.dp, SonanceColors.ElectricCyan.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(
                    painter = painterResource(R.drawable.equalizer),
                    contentDescription = null,
                    tint = SonanceColors.ElectricCyan,
                    modifier = Modifier.size(22.dp)
                  )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Buka Dolby Atmos / Panel Sistem HP",
                    style = MaterialTheme.typography.titleMedium.copy(
                      fontWeight = FontWeight.Bold,
                      fontSize = 14.5.sp
                    ),
                    color = Color(0xFFF1F5F9)
                  )
                  Spacer(Modifier.height(2.dp))
                  Text(
                    text = "Akses modul Dolby Atmos, DTS, atau Sound Booster bawaan ponsel",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = Color(0xFF94A3B8)
                  )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = Color(0xFF1E1E2C)
                ) {
                  Text(
                    text = "Buka ↗",
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontWeight = FontWeight.Bold,
                      fontSize = 11.sp
                    ),
                    color = SonanceColors.ElectricCyan,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                  )
                }
              }
            }

            // Dolby Atmos Presets
            SonanceSectionHeader("Profil Spasial Dolby Atmos")
            SonanceCard {
              DOLBY_PRESETS.forEachIndexed { index, preset ->
                PresetDetailRow(
                  item = preset,
                  currentGains = bandGains,
                  enabled = enabled,
                  onSelect = {
                    viewModel.setEnabled(true)
                    viewModel.setBandsGains(preset.gains, fromUser = true)
                  }
                )
                if (index < DOLBY_PRESETS.lastIndex) SonanceDivider()
              }
            }

            // Dirac HD Presets
            SonanceSectionHeader("Profil Bioskop Dirac HD")
            SonanceCard {
              DIRAC_PRESETS.forEachIndexed { index, preset ->
                PresetDetailRow(
                  item = preset,
                  currentGains = bandGains,
                  enabled = enabled,
                  onSelect = {
                    viewModel.setEnabled(true)
                    viewModel.setBandsGains(preset.gains, fromUser = true)
                  }
                )
                if (index < DIRAC_PRESETS.lastIndex) SonanceDivider()
              }
            }

            // Acoustic Signatures
            SonanceSectionHeader("Profil Karakter Akustik")
            SonanceCard {
              ACOUSTIC_SIGNATURES.forEachIndexed { index, preset ->
                PresetDetailRow(
                  item = preset,
                  currentGains = bandGains,
                  enabled = enabled,
                  onSelect = {
                    viewModel.setEnabled(true)
                    viewModel.setBandsGains(preset.gains, fromUser = true)
                  }
                )
                if (index < ACOUSTIC_SIGNATURES.lastIndex) SonanceDivider()
              }
            }

            // Custom User Profiles
            if (customProfiles.isNotEmpty()) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                SonanceSectionHeader("Profil Kustom Tersimpan")
                Text(
                  text = "Kelola Profil",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = SonanceColors.AudioGreen
                  ),
                  modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { showManageDialog = true }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                )
              }
              SonanceCard {
                customProfiles.forEachIndexed { index, profile ->
                  val pGains = profile.bands.map { (it.gain * 50.0).toFloat() }.toFloatArray()
                  val isSelected = bandGains.indices.all { i ->
                    i < pGains.size && abs(bandGains[i] - pGains[i]) < 10f
                  }
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clickable {
                        viewModel.setEnabled(true)
                        viewModel.setBandsGains(pGains, fromUser = true)
                      }
                      .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Box(
                      modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (isSelected && enabled) SonanceColors.AudioGreen else Color(0xFF38384E))
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = profile.name,
                        style = MaterialTheme.typography.titleMedium.copy(
                          fontWeight = FontWeight.SemiBold,
                          fontSize = 14.sp
                        ),
                        color = if (isSelected && enabled) SonanceColors.AudioGreen else Color(0xFFF1F5F9)
                      )
                      Text(
                        text = "Profil kustom tersimpan pengguna",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                        color = Color(0xFF8E8E9F)
                      )
                    }
                  }
                  if (index < customProfiles.lastIndex) SonanceDivider()
                }
              }
            }
          }
        }
      }

      Spacer(
        Modifier.windowInsetsPadding(
          LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom)
        )
      )
    }
  }
}

@Composable
private fun PresetDetailRow(
  item: PresetProfileItem,
  currentGains: FloatArray,
  enabled: Boolean,
  onSelect: () -> Unit
) {
  val isSelected = currentGains.indices.all { i ->
    i < item.gains.size && abs(currentGains[i] - item.gains[i]) < 10f
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onSelect)
      .padding(horizontal = 16.dp, vertical = 13.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Box(
      modifier = Modifier
        .size(10.dp)
        .clip(CircleShape)
        .background(if (isSelected && enabled) SonanceColors.AudioGreen else Color(0xFF38384E))
    )
    Spacer(Modifier.width(14.dp))
    Column(modifier = Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = item.name,
          style = MaterialTheme.typography.titleMedium.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
          ),
          color = if (isSelected && enabled) SonanceColors.AudioGreen else Color(0xFFF1F5F9)
        )
        Spacer(Modifier.width(8.dp))
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = Color(0xFF181824)
        ) {
          Text(
            text = item.category,
            style = MaterialTheme.typography.labelSmall.copy(
              fontWeight = FontWeight.SemiBold,
              fontSize = 9.5.sp
            ),
            color = Color(0xFF94A3B8),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
          )
        }
      }
      Spacer(Modifier.height(3.dp))
      Text(
        text = item.description,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
        color = Color(0xFF8E8E9F)
      )
    }
  }
}

@Composable
private fun InteractiveSonicCanvas(
  bandGains: FloatArray,
  enabled: Boolean,
  onBandChange: (Int, Float) -> Unit,
  modifier: Modifier = Modifier
) {
  var activeDragIndex by remember { mutableIntStateOf(-1) }

  BoxWithConstraints(
    modifier = modifier
      .clip(RoundedCornerShape(12.dp))
      .background(Color(0xFF06060B))
      .border(0.5.dp, Color(0xFF1E1E2C), RoundedCornerShape(12.dp))
      .pointerInput(enabled) {
        if (!enabled) return@pointerInput
        detectDragGestures(
          onDragStart = { offset ->
            val w = size.width
            val nearest = (0..9).minByOrNull { i ->
              val px = (i.toFloat() / 9f) * w
              abs(px - offset.x)
            } ?: -1
            activeDragIndex = nearest
          },
          onDrag = { change, _ ->
            change.consume()
            if (activeDragIndex in 0..9) {
              val h = size.height
              val relativeY = change.position.y.coerceIn(0f, h.toFloat())
              val fraction = 1f - (relativeY / h.toFloat())
              val newGain = (-600f + fraction * 1200f).coerceIn(-600f, 600f)
              onBandChange(activeDragIndex, newGain)
            }
          },
          onDragEnd = { activeDragIndex = -1 },
          onDragCancel = { activeDragIndex = -1 }
        )
      }
      .padding(horizontal = 10.dp, vertical = 6.dp)
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      val centerY = h / 2f

      drawLine(
        color = Color(0xFF242436),
        start = Offset(0f, centerY),
        end = Offset(w, centerY),
        strokeWidth = 1.dp.toPx()
      )

      val quarterY = h / 4f
      drawLine(
        color = Color(0xFF141420),
        start = Offset(0f, centerY - quarterY),
        end = Offset(w, centerY - quarterY),
        strokeWidth = 0.5.dp.toPx()
      )
      drawLine(
        color = Color(0xFF141420),
        start = Offset(0f, centerY + quarterY),
        end = Offset(w, centerY + quarterY),
        strokeWidth = 0.5.dp.toPx()
      )

      if (bandGains.size >= 10) {
        val points = mutableListOf<Offset>()
        for (i in 0..9) {
          val px = (i.toFloat() / 9f) * w
          val gain = bandGains[i].coerceIn(-600f, 600f)
          val fraction = (gain - (-600f)) / 1200f
          val py = (1f - fraction) * (h - 8f) + 4f
          points.add(Offset(px, py))
        }

        val strokePath = Path()
        val fillPath = Path()

        strokePath.moveTo(points[0].x, points[0].y)
        fillPath.moveTo(points[0].x, centerY)
        fillPath.lineTo(points[0].x, points[0].y)

        for (i in 0 until points.size - 1) {
          val p0 = points[i]
          val p1 = points[i + 1]
          val cpX = p0.x + (p1.x - p0.x) / 2f
          strokePath.cubicTo(cpX, p0.y, cpX, p1.y, p1.x, p1.y)
          fillPath.cubicTo(cpX, p0.y, cpX, p1.y, p1.x, p1.y)
        }

        fillPath.lineTo(points.last().x, centerY)
        fillPath.close()

        val glowColor = if (enabled) SonanceColors.AudioGreen else Color(0xFF64748B)

        drawPath(
          path = fillPath,
          brush = Brush.verticalGradient(
            colors = listOf(
              glowColor.copy(alpha = if (enabled) 0.25f else 0.08f),
              glowColor.copy(alpha = 0.03f)
            ),
            startY = 0f,
            endY = h
          )
        )

        drawPath(
          path = strokePath,
          color = glowColor,
          style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )

        points.forEachIndexed { i, pt ->
          val isDragging = i == activeDragIndex
          if (isDragging) {
            drawCircle(
              color = SonanceColors.AudioGreen.copy(alpha = 0.35f),
              radius = 8.dp.toPx(),
              center = pt
            )
          }
          drawCircle(
            color = if (isDragging) Color.White else (if (enabled) SonanceColors.AudioGreen else Color(0xFF94A3B8)),
            radius = if (isDragging) 4.5.dp.toPx() else 3.dp.toPx(),
            center = pt
          )
        }
      }
    }
  }
}

@Composable
private fun FiveBandTactileColumn(
  title: String,
  freq: String,
  gain: Float,
  enabled: Boolean,
  onGainChange: (Float) -> Unit,
  onReset: () -> Unit,
  modifier: Modifier = Modifier
) {
  val dbValue = gain / 50f
  val formattedDb = when {
    abs(dbValue) < 0.1f -> "0.0"
    dbValue > 0f -> "+%.1f".format(dbValue)
    else -> "%.1f".format(dbValue)
  }

  val textColor = when {
    !enabled -> Color(0xFF475569)
    dbValue > 0.1f -> SonanceColors.AudioGreen
    dbValue < -0.1f -> SonanceColors.ElectricCyan
    else -> Color(0xFF8E8E9F)
  }

  Column(
    modifier = modifier.padding(horizontal = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.labelMedium.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp
      ),
      color = Color(0xFFF1F5F9)
    )

    Text(
      text = formattedDb,
      style = MaterialTheme.typography.labelSmall.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        fontFamily = FontFamily.Monospace
      ),
      color = textColor
    )

    Spacer(Modifier.height(8.dp))

    BoxWithConstraints(
      modifier = Modifier
        .fillMaxWidth()
        .height(175.dp)
        .pointerInput(enabled) {
          if (!enabled) return@pointerInput
          detectTapGestures(
            onDoubleTap = { onReset() },
            onTap = { offset ->
              val totalHeight = size.height
              val capHeight = 22.dp.toPx()
              val effectiveHeight = totalHeight - capHeight
              val relativeY = (offset.y - capHeight / 2f).coerceIn(0f, effectiveHeight)
              val fraction = 1f - (relativeY / effectiveHeight)
              val newGain = (-600f + fraction * 1200f).coerceIn(-600f, 600f)
              onGainChange(newGain)
            }
          )
        }
        .pointerInput(enabled) {
          if (!enabled) return@pointerInput
          detectVerticalDragGestures { _, dragAmount ->
            val totalHeight = size.height
            val capHeight = 22.dp.toPx()
            val effectiveHeight = (totalHeight - capHeight).coerceAtLeast(1f)
            val deltaGain = - (dragAmount / effectiveHeight) * 1200f
            onGainChange((gain + deltaGain).coerceIn(-600f, 600f))
          }
        },
      contentAlignment = Alignment.Center
    ) {
      val totalHeightPx = constraints.maxHeight.toFloat()
      val capHeightDp = 22.dp
      val capHeightPx = with(LocalDensity.current) { capHeightDp.toPx() }
      val effectiveHeightPx = (totalHeightPx - capHeightPx).coerceAtLeast(1f)
      val fraction = ((gain - (-600f)) / 1200f).coerceIn(0f, 1f)
      val capCenterYPx = capHeightPx / 2f + (1f - fraction) * effectiveHeightPx
      val centerYPx = totalHeightPx / 2f

      Canvas(modifier = Modifier.fillMaxSize()) {
        val centerX = size.width / 2f
        val trackWidth = 6.dp.toPx()
        val trackRadius = 3.dp.toPx()

        drawRoundRect(
          color = Color(0xFF181824),
          topLeft = Offset(centerX - trackWidth / 2f, capHeightPx / 2f),
          size = Size(trackWidth, effectiveHeightPx),
          cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackRadius, trackRadius)
        )

        drawLine(
          color = Color(0xFF38384E),
          start = Offset(centerX - 10.dp.toPx(), centerYPx),
          end = Offset(centerX + 10.dp.toPx(), centerYPx),
          strokeWidth = 1.dp.toPx()
        )

        if (enabled && abs(capCenterYPx - centerYPx) > 1f) {
          val beamColor = if (gain > 0f) SonanceColors.AudioGreen else SonanceColors.ElectricCyan
          val topY = minOf(capCenterYPx, centerYPx)
          val beamHeight = abs(capCenterYPx - centerYPx)
          drawRoundRect(
            color = beamColor,
            topLeft = Offset(centerX - trackWidth / 2f, topY),
            size = Size(trackWidth, beamHeight),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackRadius, trackRadius)
          )
        }
      }

      val capOffsetDp = with(LocalDensity.current) { (capCenterYPx - capHeightPx / 2f).toDp() }
      Surface(
        modifier = Modifier
          .align(Alignment.TopCenter)
          .offset(y = capOffsetDp)
          .width(42.dp)
          .height(capHeightDp),
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFF222232),
        border = BorderStroke(
          1.dp,
          if (enabled && abs(dbValue) > 0.1f) {
            if (dbValue > 0f) SonanceColors.AudioGreen.copy(alpha = 0.7f) else SonanceColors.ElectricCyan.copy(alpha = 0.7f)
          } else Color(0xFF38384E)
        )
      ) {
        Box(contentAlignment = Alignment.Center) {
          Box(
            modifier = Modifier
              .width(20.dp)
              .height(3.dp)
              .clip(RoundedCornerShape(1.5.dp))
              .background(
                if (enabled && abs(dbValue) > 0.1f) {
                  if (dbValue > 0f) SonanceColors.AudioGreen else SonanceColors.ElectricCyan
                } else Color(0xFF6E6E85)
              )
          )
        }
      }
    }

    Spacer(Modifier.height(6.dp))

    Text(
      text = freq,
      style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
      color = Color(0xFF8E8E9F),
      textAlign = TextAlign.Center
    )
  }
}

@Composable
private fun TenBandPrecisionColumn(
  freqLabel: String,
  gain: Float,
  enabled: Boolean,
  onGainChange: (Float) -> Unit,
  onResetGain: () -> Unit,
  modifier: Modifier = Modifier
) {
  val dbValue = gain / 50f
  val formattedDb = when {
    abs(dbValue) < 0.1f -> "0.0"
    dbValue > 0f -> "+%.1f".format(dbValue)
    else -> "%.1f".format(dbValue)
  }

  val textColor = when {
    !enabled -> Color(0xFF475569)
    dbValue > 0.1f -> SonanceColors.AudioGreen
    dbValue < -0.1f -> SonanceColors.ElectricCyan
    else -> Color(0xFF8E8E9F)
  }

  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Text(
      text = formattedDb,
      style = MaterialTheme.typography.labelSmall.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 9.sp,
        fontFamily = FontFamily.Monospace
      ),
      color = textColor,
      maxLines = 1,
      textAlign = TextAlign.Center
    )

    Spacer(Modifier.height(4.dp))

    BoxWithConstraints(
      modifier = Modifier
        .fillMaxWidth()
        .height(175.dp)
        .pointerInput(enabled) {
          if (!enabled) return@pointerInput
          detectTapGestures(
            onDoubleTap = { onResetGain() },
            onTap = { offset ->
              val totalHeight = size.height
              val capHeight = 16.dp.toPx()
              val effectiveHeight = totalHeight - capHeight
              val relativeY = (offset.y - capHeight / 2f).coerceIn(0f, effectiveHeight)
              val fraction = 1f - (relativeY / effectiveHeight)
              val newGain = (-600f + fraction * 1200f).coerceIn(-600f, 600f)
              onGainChange(newGain)
            }
          )
        }
        .pointerInput(enabled) {
          if (!enabled) return@pointerInput
          detectVerticalDragGestures { _, dragAmount ->
            val totalHeight = size.height
            val capHeight = 16.dp.toPx()
            val effectiveHeight = (totalHeight - capHeight).coerceAtLeast(1f)
            val deltaGain = - (dragAmount / effectiveHeight) * 1200f
            onGainChange((gain + deltaGain).coerceIn(-600f, 600f))
          }
        },
      contentAlignment = Alignment.Center
    ) {
      val totalHeightPx = constraints.maxHeight.toFloat()
      val capHeightDp = 16.dp
      val capHeightPx = with(LocalDensity.current) { capHeightDp.toPx() }
      val effectiveHeightPx = (totalHeightPx - capHeightPx).coerceAtLeast(1f)
      val fraction = ((gain - (-600f)) / 1200f).coerceIn(0f, 1f)
      val capCenterYPx = capHeightPx / 2f + (1f - fraction) * effectiveHeightPx
      val centerYPx = totalHeightPx / 2f

      Canvas(modifier = Modifier.fillMaxSize()) {
        val centerX = size.width / 2f
        val trackWidth = 3.5.dp.toPx()
        val trackRadius = 1.75.dp.toPx()

        drawRoundRect(
          color = Color(0xFF181824),
          topLeft = Offset(centerX - trackWidth / 2f, capHeightPx / 2f),
          size = Size(trackWidth, effectiveHeightPx),
          cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackRadius, trackRadius)
        )

        drawLine(
          color = Color(0xFF38384E),
          start = Offset(centerX - 6.dp.toPx(), centerYPx),
          end = Offset(centerX + 6.dp.toPx(), centerYPx),
          strokeWidth = 1.dp.toPx()
        )

        if (enabled && abs(capCenterYPx - centerYPx) > 1f) {
          val beamColor = if (gain > 0f) SonanceColors.AudioGreen else SonanceColors.ElectricCyan
          val topY = minOf(capCenterYPx, centerYPx)
          val beamHeight = abs(capCenterYPx - centerYPx)
          drawRoundRect(
            color = beamColor,
            topLeft = Offset(centerX - trackWidth / 2f, topY),
            size = Size(trackWidth, beamHeight),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackRadius, trackRadius)
          )
        }
      }

      val capOffsetDp = with(LocalDensity.current) { (capCenterYPx - capHeightPx / 2f).toDp() }
      Box(
        modifier = Modifier
          .align(Alignment.TopCenter)
          .offset(y = capOffsetDp)
          .width(26.dp)
          .height(capHeightDp)
          .clip(RoundedCornerShape(4.dp))
          .background(Color(0xFF222232))
          .border(
            1.dp,
            if (enabled && abs(dbValue) > 0.1f) {
              if (dbValue > 0f) SonanceColors.AudioGreen.copy(alpha = 0.7f)
              else SonanceColors.ElectricCyan.copy(alpha = 0.7f)
            } else Color(0xFF38384E),
            RoundedCornerShape(4.dp)
          ),
        contentAlignment = Alignment.Center
      ) {
        Box(
          modifier = Modifier
            .width(14.dp)
            .height(2.dp)
            .clip(RoundedCornerShape(1.dp))
            .background(
              if (enabled && abs(dbValue) > 0.1f) {
                if (dbValue > 0f) SonanceColors.AudioGreen else SonanceColors.ElectricCyan
              } else Color(0xFF6E6E85)
            )
        )
      }
    }

    Spacer(Modifier.height(4.dp))

    Text(
      text = freqLabel,
      style = MaterialTheme.typography.labelSmall.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp
      ),
      color = Color(0xFF94A3B8),
      textAlign = TextAlign.Center
    )
  }
}

@Composable
private fun StudioPresetsRow(
  currentGains: FloatArray,
  customProfiles: List<SavedEQProfile>,
  enabled: Boolean,
  onApplyPreset: (FloatArray) -> Unit
) {
  val defaultPresets = remember {
    listOf(
      "Flat" to floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
      "Dolby Open" to floatArrayOf(150f, 180f, 220f, 180f, 160f, 210f, 250f, 280f, 180f, 80f),
      "Dolby Rich" to floatArrayOf(100f, 160f, 200f, 220f, 280f, 260f, 240f, 200f, 150f, 50f),
      "Dirac Music" to floatArrayOf(200f, 140f, 80f, 0f, 30f, 80f, 140f, 200f, 280f, 350f),
      "Bass Boost" to floatArrayOf(350f, 280f, 200f, 100f, 0f, 0f, 0f, 50f, 100f, 150f),
      "V-Shape" to floatArrayOf(350f, 240f, 120f, -40f, -80f, 0f, 100f, 200f, 300f, 350f),
      "Vocal" to floatArrayOf(-200f, -100f, 0f, 150f, 250f, 250f, 150f, 50f, 0f, -100f),
      "Acoustic" to floatArrayOf(150f, 120f, 80f, 50f, 80f, 100f, 120f, 150f, 120f, 80f),
      "Electronic" to floatArrayOf(400f, 300f, 150f, 0f, -100f, 50f, 150f, 250f, 350f, 400f),
      "Rock" to floatArrayOf(300f, 200f, 100f, 0f, -50f, 80f, 150f, 200f, 250f, 300f),
      "Jazz" to floatArrayOf(150f, 100f, 50f, 100f, 150f, 120f, 100f, 150f, 180f, 150f)
    )
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    customProfiles.forEach { profile ->
      val profileGains = profile.bands.map { (it.gain * 50.0).toFloat() }.toFloatArray()
      val isSelected = currentGains.indices.all { i ->
        i < profileGains.size && abs(currentGains[i] - profileGains[i]) < 10f
      }
      PresetCapsule(
        label = profile.name,
        isSelected = isSelected && enabled,
        isCustom = true,
        onClick = { onApplyPreset(profileGains) }
      )
    }

    defaultPresets.forEach { (name, gains) ->
      val isSelected = currentGains.indices.all { i ->
        i < gains.size && abs(currentGains[i] - gains[i]) < 10f
      }
      PresetCapsule(
        label = name,
        isSelected = isSelected && enabled,
        isCustom = false,
        onClick = { onApplyPreset(gains) }
      )
    }
  }
}

@Composable
private fun PresetCapsule(
  label: String,
  isSelected: Boolean,
  isCustom: Boolean,
  onClick: () -> Unit
) {
  val bgColor = if (isSelected) Color(0xFF1E2820) else Color(0xFF14141E)
  val borderColor = if (isSelected) SonanceColors.AudioGreen else Color(0xFF242436)
  val textColor = if (isSelected) SonanceColors.AudioGreen else Color(0xFF94A3B8)

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = bgColor,
    border = BorderStroke(1.dp, borderColor),
    modifier = Modifier.clickable(onClick = onClick)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      if (isSelected) {
        Box(
          modifier = Modifier
            .size(5.dp)
            .clip(RoundedCornerShape(2.5.dp))
            .background(SonanceColors.AudioGreen)
        )
        Spacer(Modifier.width(6.dp))
      }
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(
          fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
          fontSize = 12.5.sp
        ),
        color = textColor
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SavePresetDialog(
  onDismiss: () -> Unit,
  onSave: (String) -> Unit
) {
  var name by remember { mutableStateOf("") }

  BasicAlertDialog(onDismissRequest = onDismiss) {
    Surface(
      modifier = Modifier.padding(24.dp).widthIn(max = 340.dp),
      shape = RoundedCornerShape(20.dp),
      color = Color(0xFF12121C),
      border = BorderStroke(1.dp, Color(0xFF28283C))
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        Text(
          text = "Simpan Preset Kustom",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = Color(0xFFF1F5F9)
        )

        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Nama Preset") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = SonanceColors.AudioGreen,
            unfocusedBorderColor = Color(0xFF38384E),
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White
          )
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
        ) {
          TextButton(onClick = onDismiss) {
            Text("Batal", color = Color(0xFF94A3B8))
          }
          Button(
            onClick = { if (name.isNotBlank()) onSave(name.trim()) },
            enabled = name.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = SonanceColors.AudioGreen)
          ) {
            Text("Simpan", color = Color.Black, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManagePresetsDialog(
  customProfiles: List<SavedEQProfile>,
  onDismiss: () -> Unit,
  onDeleteSelected: (List<String>) -> Unit
) {
  val selectedIds = remember { mutableStateListOf<String>() }

  BasicAlertDialog(onDismissRequest = onDismiss) {
    Surface(
      modifier = Modifier.padding(24.dp).widthIn(max = 340.dp),
      shape = RoundedCornerShape(20.dp),
      color = Color(0xFF12121C),
      border = BorderStroke(1.dp, Color(0xFF28283C))
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        Text(
          text = "Kelola Preset Kustom",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = Color(0xFFF1F5F9)
        )

        if (customProfiles.isEmpty()) {
          Text(
            text = "Tidak ada preset kustom tersimpan",
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFF8E8E9F)
          )
        } else {
          LazyColumn(
            modifier = Modifier.heightIn(max = 240.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            items(customProfiles) { profile ->
              val isSelected = selectedIds.contains(profile.id)
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(8.dp))
                  .clickable {
                    if (isSelected) selectedIds.remove(profile.id)
                    else selectedIds.add(profile.id)
                  }
                  .padding(vertical = 4.dp)
              ) {
                Checkbox(
                  checked = isSelected,
                  onCheckedChange = {
                    if (it == true) selectedIds.add(profile.id)
                    else selectedIds.remove(profile.id)
                  },
                  colors = CheckboxDefaults.colors(
                    checkedColor = SonanceColors.AudioGreen,
                    checkmarkColor = Color.Black
                  )
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = profile.name,
                  style = MaterialTheme.typography.bodyMedium,
                  color = Color(0xFFF1F5F9)
                )
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
        ) {
          TextButton(onClick = onDismiss) {
            Text("Tutup", color = Color(0xFF94A3B8))
          }
          if (selectedIds.isNotEmpty()) {
            Button(
              onClick = { onDeleteSelected(selectedIds.toList()) },
              colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
              Text("Hapus", color = Color.White)
            }
          }
        }
      }
    }
  }
}
