package com.music.echo.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.music.echo.extensions.AddonEndpoint
import com.music.echo.extensions.ExtensionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.PreferExtensionAudioKey
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.SonanceCard
import echo.music.iad1tya.ui.component.SonanceDivider
import echo.music.iad1tya.ui.component.SonanceNavRow
import echo.music.iad1tya.ui.component.SonanceSectionHeader
import echo.music.iad1tya.ui.component.SonanceToggleRow
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.theme.SonanceColors
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.rememberPreference
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class ExtensionSettingsViewModel @Inject constructor(
    private val extensionManager: ExtensionManager
) : ViewModel() {
    private val _addons = MutableStateFlow<List<AddonEndpoint>>(emptyList())
    val addons: StateFlow<List<AddonEndpoint>> = _addons

    init {
        loadAddons()
    }

    private fun loadAddons() {
        viewModelScope.launch {
            _addons.value = extensionManager.getAddons()
        }
    }

    fun addAddon(name: String, url: String) {
        viewModelScope.launch {
            extensionManager.addAddon(AddonEndpoint(UUID.randomUUID().toString(), name, url))
            loadAddons()
        }
    }

    fun toggleAddon(id: String, enabled: Boolean) {
        viewModelScope.launch {
            extensionManager.toggleAddon(id, enabled)
            loadAddons()
        }
    }

    fun removeAddon(id: String) {
        viewModelScope.launch {
            extensionManager.removeAddon(id)
            loadAddons()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExtensionSettingsScreen(
    navController: NavController? = null,
    scrollBehavior: TopAppBarScrollBehavior? = null,
    viewModel: ExtensionSettingsViewModel = hiltViewModel()
) {
    val addons by viewModel.addons.collectAsState()
    var showDialog by remember { mutableStateOf(false) }
    val (preferExtensionAudio, onPreferExtensionAudioChange) =
        rememberPreference(key = PreferExtensionAudioKey, defaultValue = true)
    val scrollState = rememberScrollState()
    val palette = LocalSonancePalette.current

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = palette.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Ekstensi Audio",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        ),
                        color = palette.textHigh
                    )
                },
                navigationIcon = {
                    if (navController != null) {
                        IconButton(
                            onClick = { navController.navigateUp() },
                            onLongClick = navController::backToMain
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.arrow_back),
                                contentDescription = "Kembali",
                                tint = palette.textHigh
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. PRIORITAS
            SonanceSectionHeader("Prioritas Pemutaran")
            SonanceCard {
                SonanceToggleRow(
                    icon = painterResource(R.drawable.extension),
                    title = "Utamakan Audio Ekstensi",
                    subtitle = "Cari stream FLAC atau 320 kbps sebelum YouTube Music",
                    checked = preferExtensionAudio,
                    onCheckedChange = onPreferExtensionAudioChange
                )
            }

            // 2. EKSTENSI BAWAAN
            val builtInAddons = addons.filter { ExtensionManager.isBuiltIn(it.id) }
            val customAddons = addons.filterNot { ExtensionManager.isBuiltIn(it.id) }

            if (builtInAddons.isNotEmpty()) {
                SonanceSectionHeader("Ekstensi Bawaan")
                SonanceCard {
                    builtInAddons.forEachIndexed { index, addon ->
                        val isLossless = addon.id == ExtensionManager.LOSSLESS_BUILTIN_ID || addon.url.contains("lossless", ignoreCase = true)
                        val statusBadge = if (isLossless) "FLAC Lossless" else "320 kbps HQ"

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.toggleAddon(addon.id, !addon.enabled) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.surface),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(if (isLossless) R.drawable.ic_hq else R.drawable.extension),
                                    contentDescription = null,
                                    tint = if (addon.enabled) palette.accent else palette.textLow,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = addon.name,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.5.sp
                                        ),
                                        color = if (addon.enabled) palette.textHigh else palette.textLow,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (addon.enabled) palette.accent.copy(alpha = 0.12f) else palette.surface,
                                        border = BorderStroke(0.5.dp, if (addon.enabled) palette.accent.copy(alpha = 0.35f) else palette.border)
                                    ) {
                                        Text(
                                            text = statusBadge,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp
                                            ),
                                            color = if (addon.enabled) palette.accent else palette.textLow,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = addon.url,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.5.sp
                                    ),
                                    color = palette.textLow,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Switch(
                                checked = addon.enabled,
                                onCheckedChange = { viewModel.toggleAddon(addon.id, it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = palette.accent,
                                    uncheckedThumbColor = palette.textLow,
                                    uncheckedTrackColor = palette.surface,
                                    uncheckedBorderColor = palette.border
                                )
                            )
                        }
                        if (index < builtInAddons.lastIndex) {
                            SonanceDivider()
                        }
                    }
                }
            }

            // 3. EKSTENSI TAMBAHAN
            if (customAddons.isNotEmpty()) {
                SonanceSectionHeader("Ekstensi Kustom")
                SonanceCard {
                    customAddons.forEachIndexed { index, addon ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.surface),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.extension),
                                    contentDescription = null,
                                    tint = if (addon.enabled) palette.accent else palette.textLow,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = addon.name,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.5.sp
                                    ),
                                    color = if (addon.enabled) palette.textHigh else palette.textLow,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = addon.url,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.5.sp
                                    ),
                                    color = palette.textLow,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = addon.enabled,
                                onCheckedChange = { viewModel.toggleAddon(addon.id, it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = palette.accent,
                                    uncheckedThumbColor = palette.textLow,
                                    uncheckedTrackColor = palette.surface,
                                    uncheckedBorderColor = palette.border
                                )
                            )
                            Spacer(Modifier.width(4.dp))
                            IconButton(
                                onClick = { viewModel.removeAddon(addon.id) }
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.delete),
                                    contentDescription = "Hapus",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        if (index < customAddons.lastIndex) {
                            SonanceDivider()
                        }
                    }
                }
            }

            // 4. TAMBAH SERVER
            SonanceSectionHeader("Tambah Server Endpoint")
            SonanceCard {
                SonanceNavRow(
                    icon = painterResource(R.drawable.add),
                    title = "Tambah Ekstensi Kustom",
                    subtitle = "Masukkan URL server FLAC / Lossless pihak ketiga",
                    onClick = { showDialog = true }
                )
            }

            Spacer(
                Modifier.windowInsetsPadding(
                    LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom)
                )
            )
        }
    }

    if (showDialog) {
        var name by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue("")) }
        var url by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue("")) }

        echo.music.iad1tya.ui.component.TextFieldDialog(
            title = { Text("Tambah Ekstensi") },
            textFields = listOf("Nama Ekstensi" to name, "Link URL Endpoint" to url),
            onTextFieldsChange = { index, value ->
                if (index == 0) name = value
                if (index == 1) url = value
            },
            onDismiss = { showDialog = false },
            onDoneMultiple = { inputs ->
                val finalName = inputs.getOrNull(0)?.trim() ?: ""
                val finalUrl = inputs.getOrNull(1)?.trim() ?: ""
                if (finalUrl.isNotBlank()) {
                    viewModel.addAddon(finalName, finalUrl)
                    showDialog = false
                }
            }
        )
    }
}
