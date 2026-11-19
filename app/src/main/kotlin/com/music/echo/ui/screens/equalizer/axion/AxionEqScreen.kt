package echo.music.iad1tya.ui.screens.equalizer.axion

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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Replay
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import echo.music.dsp.core.models.SavedEQProfile
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.SonanceCard
import echo.music.iad1tya.ui.component.SonanceDivider
import echo.music.iad1tya.ui.component.SonanceSectionHeader
import echo.music.iad1tya.ui.component.SonanceSegmentedControl
import echo.music.iad1tya.ui.theme.SonanceColors
import java.util.Locale
import kotlin.math.abs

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

private val ESSENTIAL_PRESETS = listOf(
  PresetProfileItem(
    name = "Pure Flat",
    category = "Referensi",
    description = "Respon frekuensi netral 0.0 dB tanpa penambahan warna suara",
    gains = floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
  ),
  PresetProfileItem(
    name = "Bass Boost",
    category = "Low-End",
    description = "Dorongan sub-bass dan mid-bass untuk dentuman yang bertenaga",
    gains = floatArrayOf(350f, 280f, 200f, 100f, 0f, 0f, 0f, 50f, 100f, 150f)
  ),
  PresetProfileItem(
    name = "Vocal Clarity",
    category = "Vokal",
    description = "Artikulasi vokal dan lirik lebih terdepan, mereduksi dengung",
    gains = floatArrayOf(-200f, -100f, 0f, 150f, 250f, 250f, 150f, 50f, 0f, -100f)
  ),
  PresetProfileItem(
    name = "Treble Air",
    category = "High-End",
    description = "Kemilau detail frekuensi tinggi dan keterbukaan instrumen tiup/petik",
    gains = floatArrayOf(-50f, 0f, 0f, 50f, 80f, 120f, 180f, 250f, 320f, 350f)
  )
)

private val GENRE_PRESETS = listOf(
  PresetProfileItem(
    name = "V-Shape",
    category = "Dinamis",
    description = "Bass bertenaga dan treble renyah dengan midrange seimbang",
    gains = floatArrayOf(350f, 240f, 120f, -40f, -80f, 0f, 100f, 200f, 300f, 350f)
  ),
  PresetProfileItem(
    name = "Acoustic",
    category = "Instrumen",
    description = "Kehangatan alami untuk rekaman instrumen akustik dan gitar",
    gains = floatArrayOf(150f, 120f, 80f, 50f, 80f, 100f, 120f, 150f, 120f, 80f)
  ),
  PresetProfileItem(
    name = "Rock Drive",
    category = "Rock",
    description = "Tekanan distorsi gitar ritmis dan ketukan drum yang tegas",
    gains = floatArrayOf(300f, 200f, 100f, 0f, -50f, 80f, 150f, 200f, 250f, 300f)
  ),
  PresetProfileItem(
    name = "Jazz Warmth",
    category = "Smooth",
    description = "Panggung intim dengan bass kontrabas lembut dan brass hangat",
    gains = floatArrayOf(150f, 100f, 50f, 100f, 150f, 120f, 100f, 150f, 180f, 150f)
  ),
  PresetProfileItem(
    name = "Electronic EDM",
    category = "Modern",
    description = "Hentakan beat sub-bass masif dan synthesizer gemerlap",
    gains = floatArrayOf(400f, 300f, 150f, 0f, -100f, 50f, 150f, 250f, 350f, 400f)
  )
)

private val SPATIAL_PRESETS = listOf(
  PresetProfileItem(
    name = "Dolby Open",
    category = "Spasial",
    description = "Panggung suara terbuka lebar, vokal lapang dan pemisahan stereo",
    gains = floatArrayOf(150f, 180f, 220f, 180f, 160f, 210f, 250f, 280f, 180f, 80f)
  ),
  PresetProfileItem(
    name = "Dolby Rich",
    category = "Spasial",
    description = "Harmonik tebal, bass hangat mendalam dan instrumen berbobot",
    gains = floatArrayOf(100f, 160f, 200f, 220f, 280f, 260f, 240f, 200f, 150f, 50f)
  ),
  PresetProfileItem(
    name = "Dolby Focused",
    category = "Spasial",
    description = "Pemusatan vokal terdepan dengan separasi instrumen latar",
    gains = floatArrayOf(-300f, -50f, 130f, 180f, 220f, 120f, 140f, 100f, -50f, -300f)
  ),
  PresetProfileItem(
    name = "Dirac Music",
    category = "Dirac HD",
    description = "Respon linear murni dengan kedalaman soundstage otentik",
    gains = floatArrayOf(200f, 140f, 80f, 0f, 30f, 80f, 140f, 200f, 280f, 350f)
  ),
  PresetProfileItem(
    name = "Dirac Cinema",
    category = "Dirac HD",
    description = "Sensasi tata suara bioskop dinamis dengan hentakan frekuensi rendah",
    gains = floatArrayOf(300f, 250f, 150f, 0f, 70f, 120f, 180f, 250f, 320f, 400f)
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
  val activeProfileTitle by viewModel.activeProfileTitle.collectAsState()

  // 0 = Preset & AutoEQ (Tab Kiri - Scrollable Library)
  // 1 = Bar Equalizer (Tab Kanan - Zero Scroll Studio Console)
  var activeTab by rememberSaveable { mutableIntStateOf(0) }
  // 0 = 5-Band, 1 = 10-Band
  var bandMode by rememberSaveable { mutableIntStateOf(0) }

  var showAutoEqSheet by remember { mutableStateOf(false) }
  var showSaveDialog by remember { mutableStateOf(false) }
  var showManageDialog by remember { mutableStateOf(false) }

  if (showAutoEqSheet) {
    AutoEqBottomSheet(
      onDismissRequest = { showAutoEqSheet = false },
      onApplyEq = { newGains ->
        viewModel.setEnabled(true)
        viewModel.applyPresetOrProfile("AutoEq", newGains)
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
              contentDescription = "Reset Flat",
              tint = Color(0xFF94A3B8)
            )
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = SonanceColors.ObsidianBlack,
          scrolledContainerColor = SonanceColors.ObsidianSurface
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
        .padding(
          top = paddingValues.calculateTopPadding() + 4.dp,
          bottom = 12.dp
        )
    ) {
      // 1. MASTER DSP PROCESSING CARD
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF0E0E18),
        border = BorderStroke(1.dp, Color(0xFF1E1E2C))
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
              modifier = Modifier
                .size(34.dp)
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
                modifier = Modifier.size(17.dp)
              )
            }
            Spacer(Modifier.width(12.dp))
            Column {
              Text(
                text = "Pemrosesan Equalizer DSP",
                style = MaterialTheme.typography.titleMedium.copy(
                  fontWeight = FontWeight.Bold,
                  fontSize = 14.sp
                ),
                color = Color(0xFFF1F5F9)
              )
              Text(
                text = if (enabled) "Filter Aktif • 32-Bit Float DSP" else "Bypass Murni (Suara Asli)",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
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
      }

      Spacer(Modifier.height(10.dp))

      // 2. TWO-TIER SUITE SELECTOR (PRESET & AUTOEQ VS BAR EQUALIZER)
      Box(modifier = Modifier.padding(horizontal = 16.dp)) {
        SonanceSegmentedControl(
          options = listOf(
            0 to "Preset & AutoEQ",
            1 to "Bar Equalizer"
          ),
          selected = activeTab,
          onSelect = { activeTab = it }
        )
      }

      Spacer(Modifier.height(10.dp))

      // 3. MAIN TAB CONTENT
      AnimatedContent(
        targetState = activeTab,
        transitionSpec = { fadeIn(tween(160)).togetherWith(fadeOut(tween(160))) },
        label = "eqMainTab",
        modifier = Modifier.weight(1f)
      ) { tab ->
        if (tab == 0) {
          // ==========================================
          // TAB 0: PRESET & AUTOEQ (SCROLLABLE LIBRARY)
          // ==========================================
          Column(
            modifier = Modifier
              .fillMaxSize()
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 16.dp)
              .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
          ) {
            // A. CLEAN FULL-WIDTH AUTOEQ SEARCH BAR
            Surface(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { showAutoEqSheet = true },
              shape = RoundedCornerShape(14.dp),
              color = Color(0xFF12121E),
              border = BorderStroke(1.dp, Color(0xFF242438))
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 14.dp, vertical = 13.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(
                  modifier = Modifier.weight(1f),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Icon(
                    painter = painterResource(R.drawable.search),
                    contentDescription = null,
                    tint = SonanceColors.AudioGreen,
                    modifier = Modifier.size(18.dp)
                  )
                  Spacer(Modifier.width(10.dp))
                  Text(
                    text = "Cari kalibrasi headphone (2.500+ AutoEq)...",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = Color(0xFF94A3B8),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
                Text(
                  text = "Cari ›",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp
                  ),
                  color = SonanceColors.AudioGreen
                )
              }
            }

            // B. PROFIL KUSTOM PENGGUNA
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
                        viewModel.applyPresetOrProfile(profile.name, pGains)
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
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = Color(0xFF8E8E9F)
                      )
                    }
                  }
                  if (index < customProfiles.lastIndex) SonanceDivider()
                }
              }
            }

            // C. PRESET ESENSIAL
            SonanceSectionHeader("Preset Esensial")
            SonanceCard {
              ESSENTIAL_PRESETS.forEachIndexed { index, preset ->
                PresetDetailRow(
                  item = preset,
                  currentGains = bandGains,
                  enabled = enabled,
                  onSelect = {
                    viewModel.setEnabled(true)
                    viewModel.applyPresetOrProfile(preset.name, preset.gains)
                  }
                )
                if (index < ESSENTIAL_PRESETS.lastIndex) SonanceDivider()
              }
            }

            // D. PRESET GENRE & KARAKTER
            SonanceSectionHeader("Genre & Karakter Suara")
            SonanceCard {
              GENRE_PRESETS.forEachIndexed { index, preset ->
                PresetDetailRow(
                  item = preset,
                  currentGains = bandGains,
                  enabled = enabled,
                  onSelect = {
                    viewModel.setEnabled(true)
                    viewModel.applyPresetOrProfile(preset.name, preset.gains)
                  }
                )
                if (index < GENRE_PRESETS.lastIndex) SonanceDivider()
              }
            }

            // E. PRESET SPASIAL (DOLBY & DIRAC)
            SonanceSectionHeader("Profil Spasial (Dolby & Dirac HD)")
            SonanceCard {
              SPATIAL_PRESETS.forEachIndexed { index, preset ->
                PresetDetailRow(
                  item = preset,
                  currentGains = bandGains,
                  enabled = enabled,
                  onSelect = {
                    viewModel.setEnabled(true)
                    viewModel.applyPresetOrProfile(preset.name, preset.gains)
                  }
                )
                if (index < SPATIAL_PRESETS.lastIndex) SonanceDivider()
              }
            }
          }
        } else {
          // ==========================================
          // TAB 1: BAR EQUALIZER (ZERO-SCROLL VIEWPORT)
          // ==========================================
          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            // A. RESPON FREKUENSI AKUSTIK CARD
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(16.dp),
              color = Color(0xFF090910),
              border = BorderStroke(1.dp, Color(0xFF1E1E2C))
            ) {
              Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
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

                  // Sub-selector: 5-Band vs 10-Band (crisp, compact, no wrapping!)
                  Row(
                    modifier = Modifier
                      .clip(RoundedCornerShape(8.dp))
                      .background(Color(0xFF14141E))
                      .border(0.5.dp, Color(0xFF26263A), RoundedCornerShape(8.dp))
                      .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                  ) {
                    listOf(0 to "5-Band", 1 to "10-Band").forEach { (m, label) ->
                      val isSelected = bandMode == m
                      Box(
                        modifier = Modifier
                          .clip(RoundedCornerShape(6.dp))
                          .background(if (isSelected) Color(0xFF26263C) else Color.Transparent)
                          .clickable { bandMode = m }
                          .padding(horizontal = 8.dp, vertical = 3.dp),
                        contentAlignment = Alignment.Center
                      ) {
                        Text(
                          text = label,
                          style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 10.sp
                          ),
                          color = if (isSelected) Color.White else Color(0xFF8E8E9F)
                        )
                      }
                    }
                  }
                }

                Spacer(Modifier.height(8.dp))

                InteractiveSonicCanvas(
                  bandGains = bandGains,
                  enabled = enabled,
                  onBandChange = { band, value -> viewModel.setBandGain(band, value) },
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp)
                )
              }
            }

            // B. FADER RACK (FILLS REMAINING SCREEN HEIGHT VIA WEIGHT)
            Surface(
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
              shape = RoundedCornerShape(18.dp),
              color = Color(0xFF0C0C14),
              border = BorderStroke(1.dp, Color(0xFF1E1E2C))
            ) {
              if (bandMode == 0) {
                // 5-Band Tactile Columns
                Row(
                  modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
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
                // 10-Band Precision Rack
                Row(
                  modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 8.dp),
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

            // C. BOTTOM TUNING STATUS & SMART SAVE ACTION
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(14.dp),
              color = Color(0xFF10101A),
              border = BorderStroke(1.dp, Color(0xFF1E1E2C))
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column {
                  Text(
                    text = "Profil Suara Aktif",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = Color(0xFF8E8E9F)
                  )
                  Text(
                    text = activeProfileTitle,
                    style = MaterialTheme.typography.titleMedium.copy(
                      fontWeight = FontWeight.Bold,
                      fontSize = 13.5.sp
                    ),
                    color = if (isDirty) SonanceColors.ElectricCyan else SonanceColors.AudioGreen
                  )
                }

                Button(
                  onClick = { showSaveDialog = true },
                  enabled = isDirty && enabled,
                  shape = RoundedCornerShape(10.dp),
                  colors = ButtonDefaults.buttonColors(
                    containerColor = SonanceColors.AudioGreen,
                    contentColor = Color.Black,
                    disabledContainerColor = Color(0xFF1E1E2C),
                    disabledContentColor = Color(0xFF4B4B60)
                  ),
                  contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                  Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                  )
                  Spacer(Modifier.width(6.dp))
                  Text(
                    text = if (isDirty) "Simpan Tuning" else "Tersimpan",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                  )
                }
              }
            }
          }
        }
      }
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
      .padding(horizontal = 16.dp, vertical = 12.dp),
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
    dbValue > 0f -> String.format(Locale.US, "+%.1f", dbValue)
    else -> String.format(Locale.US, "%.1f", dbValue)
  }

  val textColor = when {
    !enabled -> Color(0xFF475569)
    dbValue > 0.1f -> SonanceColors.AudioGreen
    dbValue < -0.1f -> SonanceColors.ElectricCyan
    else -> Color(0xFF8E8E9F)
  }

  Column(
    modifier = modifier
      .fillMaxHeight()
      .padding(horizontal = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.labelMedium.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 11.5.sp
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

    Spacer(Modifier.height(6.dp))

    BoxWithConstraints(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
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
            val deltaGain = -(dragAmount / effectiveHeight) * 1200f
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
        val trackWidth = 5.dp.toPx()
        val trackRadius = 2.5.dp.toPx()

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
          .width(38.dp)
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
              .width(18.dp)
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
    dbValue > 0f -> String.format(Locale.US, "+%.1f", dbValue)
    else -> String.format(Locale.US, "%.1f", dbValue)
  }

  val textColor = when {
    !enabled -> Color(0xFF475569)
    dbValue > 0.1f -> SonanceColors.AudioGreen
    dbValue < -0.1f -> SonanceColors.ElectricCyan
    else -> Color(0xFF8E8E9F)
  }

  Column(
    modifier = modifier.fillMaxHeight(),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Text(
      text = formattedDb,
      style = MaterialTheme.typography.labelSmall.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 8.5.sp,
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
        .weight(1f)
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
            val deltaGain = -(dragAmount / effectiveHeight) * 1200f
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
          .width(24.dp)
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
            .width(12.dp)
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
        fontSize = 9.5.sp
      ),
      color = Color(0xFF94A3B8),
      textAlign = TextAlign.Center
    )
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
      modifier = Modifier
        .padding(24.dp)
        .widthIn(max = 340.dp),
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
      modifier = Modifier
        .padding(24.dp)
        .widthIn(max = 340.dp),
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
