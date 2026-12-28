package vex.sonance.app.ui.screens.equalizer.axion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import java.util.Locale
import kotlin.math.abs
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.R
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageInputField
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageSegmentedTabs
import vex.sonance.app.ui.component.StageStatusStrip
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.component.StageTopHeader
import vex.sonance.app.ui.component.StageUndoBar
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.dsp.core.models.SavedEQProfile

private val EQ_10_LABELS = arrayOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

data class FiveBandSpec(
  val title: String,
  val subtitle: String,
  val indices: List<Int>,
)

private val FIVE_BAND_SPECS =
  listOf(
    FiveBandSpec("SUB", "60 Hz", listOf(0, 1)),
    FiveBandSpec("BASS", "250 Hz", listOf(2, 3)),
    FiveBandSpec("MID", "1 kHz", listOf(4, 5)),
    FiveBandSpec("PRES", "4 kHz", listOf(6, 7)),
    FiveBandSpec("AIR", "14 kHz", listOf(8, 9)),
  )

data class PresetProfileItem(
  val name: String,
  val category: String,
  val description: String,
  val gains: FloatArray,
)

private val ESSENTIAL_PRESETS =
  listOf(
    PresetProfileItem(
      name = "Pure Flat",
      category = "Referensi",
      description = "Respon frekuensi netral 0.0 dB tanpa penambahan warna suara",
      gains = floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
    ),
    PresetProfileItem(
      name = "Bass Boost",
      category = "Low-End",
      description = "Dorongan sub-bass dan mid-bass untuk dentuman yang bertenaga",
      gains = floatArrayOf(350f, 280f, 200f, 100f, 0f, 0f, 0f, 50f, 100f, 150f),
    ),
    PresetProfileItem(
      name = "Vocal Clarity",
      category = "Vokal",
      description = "Artikulasi vokal dan lirik lebih terdepan, mereduksi dengung",
      gains = floatArrayOf(-200f, -100f, 0f, 150f, 250f, 250f, 150f, 50f, 0f, -100f),
    ),
    PresetProfileItem(
      name = "Treble Air",
      category = "High-End",
      description = "Kemilau detail frekuensi tinggi dan keterbukaan instrumen tiup/petik",
      gains = floatArrayOf(-50f, 0f, 0f, 50f, 80f, 120f, 180f, 250f, 320f, 350f),
    ),
  )

private val GENRE_PRESETS =
  listOf(
    PresetProfileItem(
      name = "V-Shape",
      category = "Dinamis",
      description = "Bass bertenaga dan treble renyah dengan midrange seimbang",
      gains = floatArrayOf(350f, 240f, 120f, -40f, -80f, 0f, 100f, 200f, 300f, 350f),
    ),
    PresetProfileItem(
      name = "Acoustic",
      category = "Instrumen",
      description = "Kehangatan alami untuk rekaman instrumen akustik dan gitar",
      gains = floatArrayOf(150f, 120f, 80f, 50f, 80f, 100f, 120f, 150f, 120f, 80f),
    ),
    PresetProfileItem(
      name = "Rock Drive",
      category = "Rock",
      description = "Tekanan distorsi gitar ritmis dan ketukan drum yang tegas",
      gains = floatArrayOf(300f, 200f, 100f, 0f, -50f, 80f, 150f, 200f, 250f, 300f),
    ),
    PresetProfileItem(
      name = "Jazz Warmth",
      category = "Smooth",
      description = "Panggung intim dengan bass kontrabas lembut dan brass hangat",
      gains = floatArrayOf(150f, 100f, 50f, 100f, 150f, 120f, 100f, 150f, 180f, 150f),
    ),
    PresetProfileItem(
      name = "Electronic EDM",
      category = "Modern",
      description = "Hentakan beat sub-bass masif dan synthesizer gemerlap",
      gains = floatArrayOf(400f, 300f, 150f, 0f, -100f, 50f, 150f, 250f, 350f, 400f),
    ),
  )

private val SPATIAL_PRESETS =
  listOf(
    PresetProfileItem(
      name = "Dolby Open",
      category = "Spasial",
      description = "Panggung suara terbuka lebar, vokal lapang dan pemisahan stereo",
      gains = floatArrayOf(150f, 180f, 220f, 180f, 160f, 210f, 250f, 280f, 180f, 80f),
    ),
    PresetProfileItem(
      name = "Dolby Rich",
      category = "Spasial",
      description = "Harmonik tebal, bass hangat mendalam dan instrumen berbobot",
      gains = floatArrayOf(100f, 160f, 200f, 220f, 280f, 260f, 240f, 200f, 150f, 50f),
    ),
    PresetProfileItem(
      name = "Dolby Focused",
      category = "Spasial",
      description = "Pemusatan vokal terdepan dengan separasi instrumen latar",
      gains = floatArrayOf(-300f, -50f, 130f, 180f, 220f, 120f, 140f, 100f, -50f, -300f),
    ),
    PresetProfileItem(
      name = "Dirac Music",
      category = "Dirac HD",
      description = "Respon linear murni dengan kedalaman soundstage otentik",
      gains = floatArrayOf(200f, 140f, 80f, 0f, 30f, 80f, 140f, 200f, 280f, 350f),
    ),
    PresetProfileItem(
      name = "Dirac Cinema",
      category = "Dirac HD",
      description = "Sensasi tata suara bioskop dinamis dengan hentakan frekuensi rendah",
      gains = floatArrayOf(300f, 250f, 150f, 0f, 70f, 120f, 180f, 250f, 320f, 400f),
    ),
  )

private sealed interface PendingEqUndo {
  data class ResetFlat(val prevTitle: String, val prevGains: FloatArray) : PendingEqUndo
  data class DeleteProfiles(val ids: List<String>) : PendingEqUndo
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AxionEqScreen(
  onBackClick: () -> Unit,
  viewModel: AxionEqViewModel = hiltViewModel(),
) {
  val colors = SonanceStageTokens.colors
  val enabled by viewModel.enabled.collectAsState()
  val bandGains by viewModel.bandGains.collectAsState()
  val customProfiles by viewModel.customProfiles.collectAsState()
  val isDirty by viewModel.isDirty.collectAsState()
  val activeProfileTitle by viewModel.activeProfileTitle.collectAsState()

  var activeTab by rememberSaveable { mutableIntStateOf(0) }
  var bandMode by rememberSaveable { mutableIntStateOf(0) }

  var showAutoEqSheet by remember { mutableStateOf(false) }
  var showSaveDialog by remember { mutableStateOf(false) }
  var showManageDialog by remember { mutableStateOf(false) }
  var pendingUndo by remember { mutableStateOf<PendingEqUndo?>(null) }

  val visibleCustomProfiles =
    remember(customProfiles, pendingUndo) {
      val deletingIds = (pendingUndo as? PendingEqUndo.DeleteProfiles)?.ids.orEmpty().toSet()
      if (deletingIds.isEmpty()) customProfiles else customProfiles.filterNot { it.id in deletingIds }
    }

  if (showAutoEqSheet) {
    AutoEqBottomSheet(
      onDismissRequest = { showAutoEqSheet = false },
      onApplyEq = { name, source, newGains ->
        viewModel.applyAutoEqProfile(name = name, sourceLabel = source, gains = newGains)
      },
    )
  }

  if (showSaveDialog) {
    SavePresetDialog(
      onDismiss = { showSaveDialog = false },
      onSave = { name ->
        viewModel.saveCustomProfile(name)
        showSaveDialog = false
      },
    )
  }

  if (showManageDialog) {
    ManagePresetsDialog(
      customProfiles = visibleCustomProfiles,
      onDismiss = { showManageDialog = false },
      onDeleteSelected = { ids ->
        pendingUndo = PendingEqUndo.DeleteProfiles(ids)
        showManageDialog = false
      },
    )
  }

  val topPad =
    WindowInsets.systemBars.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding()
  val bottomPad =
    LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = colors.canvas,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    topBar = {
      StageTopHeader(
        kicker = "PROSESOR PARAMETRIK",
        title = "Equalizer Studio",
        onBack = onBackClick,
        actions = {
          StageKeyButton(
            contentDescription = "Reset Flat",
            onClick = {
              pendingUndo = PendingEqUndo.ResetFlat(activeProfileTitle, bandGains.copyOf())
              viewModel.reset()
            },
            size = 42.dp,
            shape = SonanceStageTokens.shapes.control,
          ) {
            Icon(
              imageVector = Icons.Rounded.Replay,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
          }
        },
        modifier = Modifier.padding(top = topPad + 8.dp, bottom = 6.dp),
      )
    },
  ) { paddingValues ->
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .windowInsetsPadding(
            LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal)
          )
          .padding(top = paddingValues.calculateTopPadding() + 4.dp)
    ) {
      ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

      Column(
        modifier = Modifier.fillMaxSize().padding(bottom = bottomPad + 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        MasterProcessingCard(
          enabled = enabled,
          onToggle = viewModel::setEnabled,
        )

        Box(modifier = Modifier.padding(horizontal = 18.dp)) {
          StageSegmentedTabs(
            items = listOf(0, 1),
            selectedItem = activeTab,
            onSelect = { activeTab = it },
            labelProvider = { if (it == 0) "Preset & AutoEQ" else "Bar Equalizer" },
            modifier = Modifier.fillMaxWidth(),
          )
        }

        AnimatedContent(
          targetState = activeTab,
          transitionSpec = { fadeIn(tween(160)).togetherWith(fadeOut(tween(140))) },
          label = "eqMainTab",
          modifier = Modifier.weight(1f),
        ) { tab ->
          if (tab == 0) {
            PresetLibraryTab(
              enabled = enabled,
              bandGains = bandGains,
              activeProfileTitle = activeProfileTitle,
              customProfiles = visibleCustomProfiles,
              onOpenAutoEq = { showAutoEqSheet = true },
              onOpenManageProfiles = { showManageDialog = true },
              onApplyProfile = { name, gains ->
                viewModel.setEnabled(true)
                viewModel.applyPresetOrProfile(name, gains)
              },
            )
          } else {
            EqualizerConsoleTab(
              enabled = enabled,
              bandGains = bandGains,
              bandMode = bandMode,
              isDirty = isDirty,
              activeProfileTitle = activeProfileTitle,
              onBandModeChange = { bandMode = it },
              onBandChange = viewModel::setBandGain,
              onMultipleBandsChange = viewModel::setMultipleBandsGains,
              onSaveClick = { showSaveDialog = true },
            )
          }
        }
      }

      val undoMessage =
        when (val undo = pendingUndo) {
          is PendingEqUndo.ResetFlat -> "Kurva EQ direset ke Pure Flat"
          is PendingEqUndo.DeleteProfiles -> "${undo.ids.size} profil kustom dihapus"
          null -> ""
        }

      StageUndoBar(
        visible = pendingUndo != null,
        message = undoMessage,
        durationMs = 4500L,
        onUndo = {
          when (val undo = pendingUndo) {
            is PendingEqUndo.ResetFlat ->
              viewModel.applyPresetOrProfile(undo.prevTitle, undo.prevGains)
            is PendingEqUndo.DeleteProfiles -> Unit
            null -> Unit
          }
          pendingUndo = null
        },
        onDismiss = {
          when (val undo = pendingUndo) {
            is PendingEqUndo.DeleteProfiles -> viewModel.deleteProfiles(undo.ids)
            is PendingEqUndo.ResetFlat -> Unit
            null -> Unit
          }
          pendingUndo = null
        },
        modifier =
          Modifier
            .align(Alignment.BottomCenter)
            .padding(horizontal = 16.dp, vertical = bottomPad + 16.dp),
      )
    }
  }
}

@Composable
private fun MasterProcessingCard(
  enabled: Boolean,
  onToggle: (Boolean) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  StageSurfaceRow(
    onClick = { onToggle(!enabled) },
    selected = enabled,
    shape = SonanceStageTokens.shapes.sleeve,
    modifier =
      Modifier
        .padding(horizontal = 18.dp)
        .semantics {
          liveRegion = LiveRegionMode.Polite
          stateDescription = if (enabled) "Equalizer aktif" else "Equalizer bypass"
        },
  ) {
    Surface(
      modifier = Modifier.size(38.dp),
      shape = SonanceStageTokens.shapes.control,
      color = if (enabled) colors.accent else colors.elevated,
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          painter = painterResource(R.drawable.equalizer),
          contentDescription = null,
          tint = if (enabled) colors.onAccent else colors.inkMuted,
          modifier = Modifier.size(18.dp),
        )
      }
    }
    Spacer(Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = "Pemrosesan Equalizer",
        style = SonanceStageTokens.type.labelStrong,
        color = colors.inkPrimary,
      )
      Text(
        text = if (enabled) "Aktif 10-band parametrik" else "Bypass aktif (suara asli)",
        style = SonanceStageTokens.type.caption,
        color = if (enabled) colors.accent else colors.inkSecondary,
      )
    }
    Surface(
      shape = SonanceStageTokens.shapes.tag,
      color = if (enabled) colors.accent else colors.elevated,
    ) {
      Text(
        text = if (enabled) "AKTIF" else "BYPASS",
        style = SonanceStageTokens.type.microTag,
        color = if (enabled) colors.onAccent else colors.inkMuted,
        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
      )
    }
  }
}

@Composable
private fun PresetLibraryTab(
  enabled: Boolean,
  bandGains: FloatArray,
  activeProfileTitle: String,
  customProfiles: List<SavedEQProfile>,
  onOpenAutoEq: () -> Unit,
  onOpenManageProfiles: () -> Unit,
  onApplyProfile: (String, FloatArray) -> Unit,
) {
  val colors = SonanceStageTokens.colors

  Column(
    modifier =
      Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 18.dp)
        .padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    StageSurfaceRow(
      onClick = onOpenAutoEq,
      shape = SonanceStageTokens.shapes.stageHero,
    ) {
      Surface(
        modifier = Modifier.size(40.dp),
        shape = SonanceStageTokens.shapes.control,
        color = colors.accent.copy(alpha = 0.16f),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            painter = painterResource(R.drawable.search),
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(19.dp),
          )
        }
      }
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "KATALOG HEADPHONE",
          style = SonanceStageTokens.type.microTag,
          color = colors.accent,
        )
        Text(
          text = "Cari kalibrasi AutoEq (8.800+ profil)",
          style = SonanceStageTokens.type.labelStrong,
          color = colors.inkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Icon(
        painter = painterResource(R.drawable.arrow_forward),
        contentDescription = null,
        tint = colors.accent,
        modifier = Modifier.size(16.dp),
      )
    }

    if (customProfiles.isNotEmpty()) {
      CustomProfilesSection(
        customProfiles = customProfiles,
        bandGains = bandGains,
        activeProfileTitle = activeProfileTitle,
        enabled = enabled,
        onManageClick = onOpenManageProfiles,
        onSelectProfile = onApplyProfile,
      )
    }

    PresetCategorySection(
      header = "Preset Esensial",
      presets = ESSENTIAL_PRESETS,
      bandGains = bandGains,
      activeProfileTitle = activeProfileTitle,
      customProfiles = customProfiles,
      enabled = enabled,
      onApplyPreset = onApplyProfile,
    )

    PresetCategorySection(
      header = "Genre & Karakter Suara",
      presets = GENRE_PRESETS,
      bandGains = bandGains,
      activeProfileTitle = activeProfileTitle,
      customProfiles = customProfiles,
      enabled = enabled,
      onApplyPreset = onApplyProfile,
    )

    PresetCategorySection(
      header = "Profil Spasial (Dolby & Dirac HD)",
      presets = SPATIAL_PRESETS,
      bandGains = bandGains,
      activeProfileTitle = activeProfileTitle,
      customProfiles = customProfiles,
      enabled = enabled,
      onApplyPreset = onApplyProfile,
    )
  }
}

@Composable
private fun CustomProfilesSection(
  customProfiles: List<SavedEQProfile>,
  bandGains: FloatArray,
  activeProfileTitle: String,
  enabled: Boolean,
  onManageClick: () -> Unit,
  onSelectProfile: (String, FloatArray) -> Unit,
) {
  val colors = SonanceStageTokens.colors

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Profil Kustom & AutoEq",
        style = SonanceStageTokens.type.sectionTitle,
        color = colors.inkPrimary,
      )
      StageActionButton(
        label = "Kelola",
        onClick = onManageClick,
        tone = StageButtonTone.Ghost,
        minHeight = 34.dp,
        shape = SonanceStageTokens.shapes.tag,
      )
    }

    val hasExactNameMatch = remember(customProfiles, activeProfileTitle) {
      customProfiles.any { it.name == activeProfileTitle }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      customProfiles.forEach { profile ->
        val profileGains = profile.bands.map { (it.gain * 50.0).toFloat() }.toFloatArray()
        val isSelected =
          if (hasExactNameMatch) profile.name == activeProfileTitle
          else gainsMatch(bandGains, profileGains)

        StageSurfaceRow(
          onClick = { onSelectProfile(profile.name, profileGains) },
          selected = isSelected && enabled,
          shape = SonanceStageTokens.shapes.row,
        ) {
          Box(
            modifier =
              Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(if (isSelected && enabled) colors.accent else colors.borderStrong)
          )
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = profile.name,
              style = SonanceStageTokens.type.labelStrong,
              color = if (isSelected && enabled) colors.accent else colors.inkPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                if (profile.deviceModel.startsWith("AutoEq")) profile.deviceModel
                else "Profil kustom tersimpan pengguna",
              style = SonanceStageTokens.type.caption,
              color = colors.inkSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun PresetCategorySection(
  header: String,
  presets: List<PresetProfileItem>,
  bandGains: FloatArray,
  activeProfileTitle: String,
  customProfiles: List<SavedEQProfile>,
  enabled: Boolean,
  onApplyPreset: (String, FloatArray) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val isCustomActive =
    remember(customProfiles, activeProfileTitle) {
      customProfiles.any { it.name == activeProfileTitle }
    }

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      text = header,
      style = SonanceStageTokens.type.sectionTitle,
      color = colors.inkPrimary,
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      presets.forEach { preset ->
        PresetDetailRow(
          item = preset,
          currentGains = bandGains,
          activeProfileTitle = activeProfileTitle,
          suppressByCustom = isCustomActive,
          enabled = enabled,
          onSelect = { onApplyPreset(preset.name, preset.gains) },
        )
      }
    }
  }
}

@Composable
private fun PresetDetailRow(
  item: PresetProfileItem,
  currentGains: FloatArray,
  activeProfileTitle: String,
  suppressByCustom: Boolean,
  enabled: Boolean,
  onSelect: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val normalizedTitle = if (activeProfileTitle == "Flat") "Pure Flat" else activeProfileTitle
  val isSelected =
    !suppressByCustom &&
      (normalizedTitle == item.name || gainsMatch(currentGains, item.gains))

  StageSurfaceRow(
    onClick = onSelect,
    selected = isSelected && enabled,
    shape = SonanceStageTokens.shapes.row,
  ) {
    Box(
      modifier =
        Modifier
          .size(10.dp)
          .clip(CircleShape)
          .background(if (isSelected && enabled) colors.accent else colors.borderStrong)
    )
    Spacer(Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = item.name,
          style = SonanceStageTokens.type.labelStrong,
          color = if (isSelected && enabled) colors.accent else colors.inkPrimary,
        )
        Surface(shape = SonanceStageTokens.shapes.tag, color = colors.elevated) {
          Text(
            text = item.category.uppercase(),
            style = SonanceStageTokens.type.microTag,
            color = colors.inkMuted,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
      }
      Text(
        text = item.description,
        style = SonanceStageTokens.type.caption,
        color = colors.inkSecondary,
      )
    }
  }
}

@Composable
private fun EqualizerConsoleTab(
  enabled: Boolean,
  bandGains: FloatArray,
  bandMode: Int,
  isDirty: Boolean,
  activeProfileTitle: String,
  onBandModeChange: (Int) -> Unit,
  onBandChange: (Int, Float) -> Unit,
  onMultipleBandsChange: (List<Int>, Float) -> Unit,
  onSaveClick: () -> Unit,
) {
  val colors = SonanceStageTokens.colors

  Column(
    modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (!enabled) {
      StageStatusStrip(
        message = "Mode Bypass aktif. Nyalakan Pemrosesan Equalizer di atas untuk mengedit band.",
      )
    }

    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = SonanceStageTokens.shapes.sleeve,
      color = colors.sleeve,
      border = BorderStroke(1.dp, colors.borderStrong),
    ) {
      Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "RESPON AKUSTIK",
            style = SonanceStageTokens.type.microTag,
            color = colors.accent,
          )
          BandModeSwitch(selectedMode = bandMode, onSelect = onBandModeChange)
        }

        Spacer(Modifier.height(8.dp))

        InteractiveSonicCanvas(
          bandGains = bandGains,
          enabled = enabled,
          bandMode = bandMode,
          onBandChange = onBandChange,
          onMultipleBandsChange = onMultipleBandsChange,
          modifier = Modifier.fillMaxWidth().height(84.dp),
        )
      }
    }

    FaderRackCard(
      bandMode = bandMode,
      bandGains = bandGains,
      enabled = enabled,
      onBandChange = onBandChange,
      onMultipleBandsChange = onMultipleBandsChange,
      modifier = Modifier.fillMaxWidth().weight(1f),
    )

    ConsoleStatusFooter(
      activeProfileTitle = activeProfileTitle,
      isDirty = isDirty,
      enabled = enabled,
      onSaveClick = onSaveClick,
    )
  }
}

@Composable
private fun BandModeSwitch(selectedMode: Int, onSelect: (Int) -> Unit) {
  val colors = SonanceStageTokens.colors
  Row(
    modifier =
      Modifier
        .clip(SonanceStageTokens.shapes.tag)
        .background(colors.tray)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.tag)
        .padding(3.dp),
    horizontalArrangement = Arrangement.spacedBy(3.dp),
  ) {
    listOf(0 to "5-Band", 1 to "10-Band").forEach { (mode, label) ->
      val isSelected = selectedMode == mode
      Box(
        modifier =
          Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (isSelected) colors.accent else colors.tray)
            .clickable { onSelect(mode) }
            .padding(horizontal = 9.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = label,
          style = SonanceStageTokens.type.microTag,
          color = if (isSelected) colors.onAccent else colors.inkSecondary,
        )
      }
    }
  }
}

@Composable
private fun FaderRackCard(
  bandMode: Int,
  bandGains: FloatArray,
  enabled: Boolean,
  onBandChange: (Int, Float) -> Unit,
  onMultipleBandsChange: (List<Int>, Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  Surface(
    modifier = modifier,
    shape = SonanceStageTokens.shapes.sleeveMirror,
    color = colors.sleeve,
    border = BorderStroke(1.dp, colors.border),
  ) {
    if (bandMode == 0) {
      Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        FIVE_BAND_SPECS.forEach { spec ->
          val avgGain = spec.indices.map { bandGains[it] }.average().toFloat()
          TactileFaderColumn(
            topTitle = spec.title,
            bottomLabel = spec.subtitle,
            gain = avgGain,
            enabled = enabled,
            style = FaderColumnStyle.FiveBand,
            onGainChange = { newGain -> onMultipleBandsChange(spec.indices, newGain) },
            onReset = { onMultipleBandsChange(spec.indices, 0f) },
            modifier = Modifier.weight(1f),
          )
        }
      }
    } else {
      Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        for (band in 0..9) {
          TactileFaderColumn(
            topTitle = null,
            bottomLabel = EQ_10_LABELS[band],
            gain = bandGains[band],
            enabled = enabled,
            style = FaderColumnStyle.TenBand,
            onGainChange = { newGain -> onBandChange(band, newGain) },
            onReset = { onBandChange(band, 0f) },
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
}

@Composable
private fun ConsoleStatusFooter(
  activeProfileTitle: String,
  isDirty: Boolean,
  enabled: Boolean,
  onSaveClick: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val saveReason =
    when {
      !enabled -> "Aktifkan EQ dulu"
      !isDirty -> "Belum ada ubahan"
      else -> null
    }

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = SonanceStageTokens.shapes.control,
    color = colors.sleeve,
    border = BorderStroke(1.dp, colors.border),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "PROFIL AKTIF",
          style = SonanceStageTokens.type.microTag,
          color = colors.inkMuted,
        )
        Text(
          text = activeProfileTitle,
          style = SonanceStageTokens.type.labelStrong,
          color = if (isDirty) colors.accent else colors.inkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      StageActionButton(
        label = if (isDirty) "Simpan Tuning" else "Tersimpan",
        onClick = onSaveClick,
        enabled = isDirty && enabled,
        disabledReason = saveReason,
        tone = StageButtonTone.Primary,
        leadingIcon = Icons.Rounded.Check,
        minHeight = 40.dp,
        shape = SonanceStageTokens.shapes.tag,
      )
    }
  }
}

@Composable
private fun InteractiveSonicCanvas(
  bandGains: FloatArray,
  enabled: Boolean,
  bandMode: Int = 0,
  onBandChange: (Int, Float) -> Unit,
  onMultipleBandsChange: ((List<Int>, Float) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  var activeDragIndex by remember { mutableIntStateOf(-1) }
  val currentOnBandChange by rememberUpdatedState(onBandChange)
  val currentOnMultipleBandsChange by rememberUpdatedState(onMultipleBandsChange)

  fun applyCurveY(pointIndex: Int, y: Float, height: Float) {
    val effectiveH = (height - 12f).coerceAtLeast(1f)
    val clampedY = (y - 6f).coerceIn(0f, effectiveH)
    val fraction = 1f - (clampedY / effectiveH)
    val newGain = (-600f + fraction * 1200f).coerceIn(-600f, 600f)
    if (bandMode == 0) {
      val spec = FIVE_BAND_SPECS[pointIndex]
      currentOnMultipleBandsChange?.invoke(spec.indices, newGain)
        ?: spec.indices.forEach { idx -> currentOnBandChange(idx, newGain) }
    } else {
      currentOnBandChange(pointIndex, newGain)
    }
  }

  BoxWithConstraints(
    modifier =
      modifier
        .clip(SonanceStageTokens.shapes.control)
        .background(colors.canvas)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.control)
        .padding(horizontal = 10.dp, vertical = 6.dp)
        .pointerInput(enabled, bandMode) {
          if (!enabled) return@pointerInput
          val numPoints = if (bandMode == 0) 5 else 10
          detectDragGestures(
            onDragStart = { offset ->
              val w = size.width.toFloat()
              val nearest =
                (0 until numPoints).minByOrNull { i ->
                  val px = (i.toFloat() / (numPoints - 1).toFloat()) * w
                  abs(px - offset.x)
                } ?: -1
              activeDragIndex = nearest
              if (activeDragIndex in 0 until numPoints) {
                applyCurveY(activeDragIndex, offset.y, size.height.toFloat())
              }
            },
            onDrag = { change, _ ->
              change.consume()
              if (activeDragIndex in 0 until numPoints) {
                applyCurveY(activeDragIndex, change.position.y, size.height.toFloat())
              }
            },
            onDragEnd = { activeDragIndex = -1 },
            onDragCancel = { activeDragIndex = -1 },
          )
        }
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      val centerY = h / 2f
      val quarterY = h / 4f
      val threeQuarterY = (h * 3f) / 4f
      val gridColor = colors.border.copy(alpha = 0.65f)

      drawLine(gridColor, Offset(0f, quarterY), Offset(w, quarterY), strokeWidth = 0.8.dp.toPx())
      drawLine(colors.borderStrong, Offset(0f, centerY), Offset(w, centerY), strokeWidth = 1.dp.toPx())
      drawLine(gridColor, Offset(0f, threeQuarterY), Offset(w, threeQuarterY), strokeWidth = 0.8.dp.toPx())

      val count = if (bandMode == 0) 5 else 10
      val effectiveH = (h - 12f).coerceAtLeast(1f)
      val points =
        List(count) { i ->
          val gainVal =
            if (bandMode == 0) {
              FIVE_BAND_SPECS[i].indices.map { bandGains[it] }.average().toFloat()
            } else {
              bandGains[i]
            }
          val fraction = ((gainVal - (-600f)) / 1200f).coerceIn(0f, 1f)
          val px = (i.toFloat() / (count - 1).toFloat()) * w
          val py = (1f - fraction) * effectiveH + 6f
          Offset(px, py)
        }

      val strokePath = Path().apply { moveTo(points[0].x, points[0].y) }
      val fillPath =
        Path().apply {
          moveTo(points[0].x, centerY)
          lineTo(points[0].x, points[0].y)
        }
      for (i in 0 until points.lastIndex) {
        val p0 = points[i]
        val p1 = points[i + 1]
        val cpX = p0.x + (p1.x - p0.x) / 2f
        strokePath.cubicTo(cpX, p0.y, cpX, p1.y, p1.x, p1.y)
        fillPath.cubicTo(cpX, p0.y, cpX, p1.y, p1.x, p1.y)
      }
      fillPath.lineTo(points.last().x, centerY)
      fillPath.close()

      val curveColor = if (enabled) colors.accent else colors.inkMuted.copy(alpha = 0.6f)
      drawPath(path = fillPath, color = curveColor.copy(alpha = if (enabled) 0.14f else 0.04f))
      drawPath(
        path = strokePath,
        color = curveColor,
        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
      )

      points.forEachIndexed { index, pt ->
        val isDragging = index == activeDragIndex
        drawCircle(
          color =
            when {
              isDragging -> colors.accent
              enabled -> colors.accent.copy(alpha = 0.9f)
              else -> colors.inkMuted
            },
          radius = if (isDragging) 5.dp.toPx() else 2.8.dp.toPx(),
          center = pt,
        )
      }
    }
  }
}

private enum class FaderColumnStyle(
  val horizontalPad: Dp,
  val dbFontSize: TextUnit,
  val dbPadH: Dp,
  val spacerDp: Dp,
  val capHeight: Dp,
  val capWidth: Dp,
  val capRadius: Dp,
  val capMarkWidth: Dp,
  val trackWidth: Dp,
  val hashHalfWidth: Dp,
  val bottomFontSize: TextUnit,
) {
  FiveBand(
    horizontalPad = 4.dp,
    dbFontSize = 10.sp,
    dbPadH = 4.dp,
    spacerDp = 6.dp,
    capHeight = 22.dp,
    capWidth = 38.dp,
    capRadius = 7.dp,
    capMarkWidth = 18.dp,
    trackWidth = 5.dp,
    hashHalfWidth = 8.dp,
    bottomFontSize = 10.sp,
  ),
  TenBand(
    horizontalPad = 0.dp,
    dbFontSize = 8.5.sp,
    dbPadH = 2.dp,
    spacerDp = 4.dp,
    capHeight = 16.dp,
    capWidth = 22.dp,
    capRadius = 5.dp,
    capMarkWidth = 10.dp,
    trackWidth = 3.dp,
    hashHalfWidth = 6.dp,
    bottomFontSize = 9.sp,
  ),
}

@Composable
private fun TactileFaderColumn(
  topTitle: String?,
  bottomLabel: String,
  gain: Float,
  enabled: Boolean,
  style: FaderColumnStyle,
  onGainChange: (Float) -> Unit,
  onReset: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val currentOnGainChange by rememberUpdatedState(onGainChange)
  val currentOnReset by rememberUpdatedState(onReset)
  var lastTapTime by remember { mutableLongStateOf(0L) }

  val dbValue = gain / 50f
  val formattedDb = formatDbValue(dbValue)
  val textColor =
    when {
      !enabled || abs(dbValue) < 0.1f -> colors.inkMuted
      dbValue > 0.1f -> colors.accent
      else -> colors.inkSecondary
    }

  Column(
    modifier = modifier.fillMaxHeight().padding(horizontal = style.horizontalPad),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    if (topTitle != null) {
      Text(
        text = topTitle,
        style = SonanceStageTokens.type.microTag,
        color = colors.inkPrimary,
      )
    }

    Text(
      text = formattedDb,
      style = SonanceStageTokens.type.numericTabular.copy(fontSize = style.dbFontSize),
      color = textColor,
      maxLines = 1,
      textAlign = TextAlign.Center,
      modifier =
        Modifier
          .clip(RoundedCornerShape(4.dp))
          .clickable(enabled = enabled) { currentOnReset() }
          .padding(horizontal = style.dbPadH, vertical = 2.dp),
    )

    Spacer(Modifier.height(style.spacerDp))

    BoxWithConstraints(
      modifier =
        Modifier
          .fillMaxWidth()
          .weight(1f)
          .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
              val down = awaitFirstDown(requireUnconsumed = false)
              val totalHeight = size.height.toFloat()
              val capHeightPx = style.capHeight.toPx()
              val effectiveHeight = (totalHeight - capHeightPx).coerceAtLeast(1f)

              fun updateGainFromY(y: Float) {
                val relativeY = (y - capHeightPx / 2f).coerceIn(0f, effectiveHeight)
                val fraction = 1f - (relativeY / effectiveHeight)
                val rawGain = (-600f + fraction * 1200f).coerceIn(-600f, 600f)
                currentOnGainChange(if (abs(rawGain) < 12f) 0f else rawGain)
              }

              val now = System.currentTimeMillis()
              if (now - lastTapTime < 300L) {
                currentOnReset()
                lastTapTime = 0L
                down.consume()
                return@awaitEachGesture
              }

              lastTapTime = now
              down.consume()
              updateGainFromY(down.position.y)

              var moved = false
              while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                if (!moved && abs(change.position.y - down.position.y) > 6f) {
                  moved = true
                  lastTapTime = 0L
                }
                change.consume()
                updateGainFromY(change.position.y)
              }
            }
          },
      contentAlignment = Alignment.Center,
    ) {
      val totalHeightPx = constraints.maxHeight.toFloat()
      val density = LocalDensity.current
      val capHeightPx = with(density) { style.capHeight.toPx() }
      val effectiveHeightPx = (totalHeightPx - capHeightPx).coerceAtLeast(1f)
      val fraction = ((gain - (-600f)) / 1200f).coerceIn(0f, 1f)
      val capCenterYPx = capHeightPx / 2f + (1f - fraction) * effectiveHeightPx
      val centerYPx = totalHeightPx / 2f

      Canvas(modifier = Modifier.fillMaxSize()) {
        val centerX = size.width / 2f
        val trackWidthPx = style.trackWidth.toPx()
        val trackRadiusPx = trackWidthPx / 2f
        drawRoundRect(
          color = colors.canvas,
          topLeft = Offset(centerX - trackWidthPx / 2f, capHeightPx / 2f),
          size = Size(trackWidthPx, effectiveHeightPx),
          cornerRadius = CornerRadius(trackRadiusPx, trackRadiusPx),
        )
        drawLine(
          color = colors.borderStrong,
          start = Offset(centerX - style.hashHalfWidth.toPx(), centerYPx),
          end = Offset(centerX + style.hashHalfWidth.toPx(), centerYPx),
          strokeWidth = 1.dp.toPx(),
        )
      }

      val capOffsetDp = with(density) { (capCenterYPx - capHeightPx / 2f).toDp() }
      val activeHighlight = enabled && abs(dbValue) > 0.1f
      Surface(
        modifier =
          Modifier
            .align(Alignment.TopCenter)
            .offset(y = capOffsetDp)
            .width(style.capWidth)
            .height(style.capHeight),
        shape = RoundedCornerShape(style.capRadius),
        color = colors.elevated,
        border = BorderStroke(1.dp, if (activeHighlight) colors.accent else colors.borderStrong),
        shadowElevation = 2.dp,
      ) {
        Box(contentAlignment = Alignment.Center) {
          Box(
            modifier =
              Modifier
                .width(style.capMarkWidth)
                .height(2.dp)
                .clip(SonanceStageTokens.shapes.orb)
                .background(if (activeHighlight) colors.accent else colors.inkMuted)
          )
        }
      }
    }

    Spacer(Modifier.height(style.spacerDp))

    Text(
      text = bottomLabel,
      style = SonanceStageTokens.type.caption.copy(fontSize = style.bottomFontSize),
      color = colors.inkSecondary,
      textAlign = TextAlign.Center,
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SavePresetDialog(
  onDismiss: () -> Unit,
  onSave: (String) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  var name by remember { mutableStateOf("") }

  BasicAlertDialog(onDismissRequest = onDismiss) {
    Surface(
      modifier = Modifier.padding(20.dp).widthIn(max = 360.dp),
      shape = SonanceStageTokens.shapes.stageHero,
      color = colors.tray,
      border = BorderStroke(1.dp, colors.borderStrong),
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text(
          text = "Simpan Preset Kustom",
          style = SonanceStageTokens.type.stageHeadline,
          color = colors.inkPrimary,
        )

        StageInputField(
          value = name,
          onValueChange = { name = it },
          placeholder = "Nama preset (mis. IEM Malam)",
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
        ) {
          StageActionButton(
            label = "Batal",
            onClick = onDismiss,
            tone = StageButtonTone.Ghost,
            minHeight = 40.dp,
          )
          StageActionButton(
            label = "Simpan",
            onClick = { if (name.isNotBlank()) onSave(name.trim()) },
            enabled = name.isNotBlank(),
            disabledReason = if (name.isBlank()) "Isi nama preset" else null,
            tone = StageButtonTone.Primary,
            minHeight = 40.dp,
          )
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
  onDeleteSelected: (List<String>) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val selectedIds = remember { mutableStateListOf<String>() }

  BasicAlertDialog(onDismissRequest = onDismiss) {
    Surface(
      modifier = Modifier.padding(20.dp).widthIn(max = 360.dp),
      shape = SonanceStageTokens.shapes.stageHero,
      color = colors.tray,
      border = BorderStroke(1.dp, colors.borderStrong),
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text(
          text = "Kelola Preset Kustom",
          style = SonanceStageTokens.type.stageHeadline,
          color = colors.inkPrimary,
        )

        if (customProfiles.isEmpty()) {
          Text(
            text = "Tidak ada preset kustom tersimpan",
            style = SonanceStageTokens.type.body,
            color = colors.inkSecondary,
          )
        } else {
          LazyColumn(
            modifier = Modifier.heightIn(max = 240.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            items(customProfiles, key = { it.id }) { profile ->
              val isSelected = selectedIds.contains(profile.id)
              val toggleSelection = {
                if (isSelected) selectedIds.remove(profile.id) else selectedIds.add(profile.id)
              }
              StageSurfaceRow(
                onClick = { toggleSelection() },
                selected = isSelected,
              ) {
                Checkbox(
                  checked = isSelected,
                  onCheckedChange = { toggleSelection() },
                  colors =
                    CheckboxDefaults.colors(
                      checkedColor = colors.accent,
                      checkmarkColor = colors.onAccent,
                    ),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = profile.name,
                  style = SonanceStageTokens.type.labelStrong,
                  color = colors.inkPrimary,
                )
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
          StageActionButton(
            label = "Tutup",
            onClick = onDismiss,
            tone = StageButtonTone.Ghost,
            minHeight = 40.dp,
          )
          if (selectedIds.isNotEmpty()) {
            StageActionButton(
              label = "Hapus (${selectedIds.size})",
              onClick = { onDeleteSelected(selectedIds.toList()) },
              tone = StageButtonTone.Danger,
              minHeight = 40.dp,
            )
          }
        }
      }
    }
  }
}

private fun gainsMatch(a: FloatArray, b: FloatArray): Boolean =
  a.indices.all { i -> i < b.size && abs(a[i] - b[i]) < 10f }

private fun formatDbValue(dbValue: Float): String =
  when {
    abs(dbValue) < 0.1f -> "0.0"
    dbValue > 0f -> String.format(Locale.US, "+%.1f", dbValue)
    else -> String.format(Locale.US, "%.1f", dbValue)
  }
