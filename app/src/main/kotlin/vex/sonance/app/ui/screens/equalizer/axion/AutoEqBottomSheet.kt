package vex.sonance.app.ui.screens.equalizer.axion

import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import vex.sonance.app.R
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageInputField
import vex.sonance.app.ui.component.StageStatusStrip
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.theme.SonanceStageTokens

@Serializable data class AutoEqItem(val name: String, val path: String)

private val AUTO_EQ_TARGET_FREQUENCIES =
  floatArrayOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
private const val AUTOEQ_CACHE_FILE = "autoeq_index_cache.json"
private const val AUTOEQ_INDEX_URL =
  "https://raw.githubusercontent.com/jaakkopasanen/AutoEq/master/results/INDEX.md"
private val AUTOEQ_INDEX_ENTRY_REGEX =
  Regex("^\\s*[-*]\\s*\\[([^\\]]+)]\\((?:\\./)?([^)]+)\\)")
private val autoEqJson = Json { ignoreUnknownKeys = true }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoEqBottomSheet(
  onDismissRequest: () -> Unit,
  onApplyEq: (name: String, source: String, gains: FloatArray) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val context = LocalContext.current
  var query by remember { mutableStateOf("") }
  var items by remember { mutableStateOf<List<AutoEqItem>>(emptyList()) }
  var applyingName by remember { mutableStateOf<String?>(null) }
  var isUpdatingDb by remember { mutableStateOf(false) }
  var statusMessage by remember { mutableStateOf<String?>(null) }
  var isErrorStatus by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()

  LaunchedEffect(Unit) {
    items = withContext(Dispatchers.IO) { loadAutoEqCatalog(context) }
  }

  val filteredItems =
    remember(query, items) {
      if (query.isBlank()) items.take(100)
      else items.filter { it.name.contains(query, ignoreCase = true) }.take(100)
    }

  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismissRequest,
    sheetState = sheetState,
    dragHandle = { BottomSheetDefaults.DragHandle(color = colors.borderStrong) },
    containerColor = colors.tray,
    shape = SonanceStageTokens.shapes.sheet,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().fillMaxHeight(0.9f).padding(horizontal = 18.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "DATABASE HEADPHONE",
            style = SonanceStageTokens.type.microTag,
            color = colors.accent,
          )
          Text(
            text = "AutoEq Profiles",
            style = SonanceStageTokens.type.stageHeadline,
            color = colors.inkPrimary,
          )
          val countText =
            if (items.isNotEmpty()) "${items.size} profil headphone & IEM" else "Memuat katalog..."
          Text(
            text = countText,
            style = SonanceStageTokens.type.caption,
            color = colors.inkSecondary,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
          )
        }

        StageActionButton(
          label = if (isUpdatingDb) "Sync..." else "Perbarui",
          onClick = {
            isUpdatingDb = true
            isErrorStatus = false
            statusMessage = "Memperbarui indeks AutoEq..."
            scope.launch(Dispatchers.IO) {
              val updated = runCatching { refreshAutoEqCatalogFromGitHub(context) }
              withContext(Dispatchers.Main) {
                isUpdatingDb = false
                updated
                  .onSuccess { list ->
                    items = list
                    isErrorStatus = false
                    statusMessage = "Berhasil memperbarui (${list.size} profil)"
                  }
                  .onFailure {
                    isErrorStatus = true
                    statusMessage = "Gagal memperbarui indeks (cek internet)"
                  }
              }
            }
          },
          enabled = !isUpdatingDb && applyingName == null,
          disabledReason = if (isUpdatingDb) "Mengunduh..." else null,
          isLoading = isUpdatingDb,
          tone = StageButtonTone.Secondary,
          leadingIcon = Icons.Rounded.Refresh,
          minHeight = 38.dp,
          shape = SonanceStageTokens.shapes.tag,
        )
      }

      if (!statusMessage.isNullOrBlank()) {
        StageStatusStrip(
          message = statusMessage!!,
          isError = isErrorStatus,
          isSuccess = !isErrorStatus && !isUpdatingDb,
        )
      }

      StageInputField(
        value = query,
        onValueChange = { query = it },
        placeholder = "Cari model headphone / IEM (mis. Sony WH-1000XM5)...",
        leadingIcon = {
          Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(18.dp),
          )
        },
      )

      if (applyingName != null) {
        StageStatusStrip(message = "Mengambil kurva kalibrasi untuk $applyingName...")
      }

      LazyColumn(
        modifier = Modifier.fillMaxWidth().weight(1f),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(
          items = filteredItems,
          key = { "${it.path}/${it.name}" },
          contentType = { "autoeq_item" },
        ) { item ->
          val sourceLabel = item.path.substringBefore("/").ifBlank { "AutoEq" }
          val isRowLoading = applyingName == item.name
          StageSurfaceRow(
            onClick = {
              if (applyingName == null) {
                applyingName = item.name
                isErrorStatus = false
                statusMessage = null
                scope.launch(Dispatchers.IO) {
                  val mapped = runCatching { fetchAndMapAutoEqGains(item) }
                  withContext(Dispatchers.Main) {
                    mapped
                      .onSuccess { gains ->
                        applyingName = null
                        onApplyEq(item.name, sourceLabel, gains)
                        onDismissRequest()
                      }
                      .onFailure { error ->
                        Log.e("AutoEq", "Error applying EQ", error)
                        applyingName = null
                        isErrorStatus = true
                        statusMessage = "Gagal memuat kurva ${item.name}"
                      }
                  }
                }
              }
            },
            enabled = applyingName == null || isRowLoading,
            selected = isRowLoading,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = item.name,
                style = SonanceStageTokens.type.labelStrong,
                color = colors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = sourceLabel,
                style = SonanceStageTokens.type.caption,
                color = colors.inkSecondary,
              )
            }
            Spacer(Modifier.width(10.dp))
            if (isRowLoading) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = colors.accent,
              )
            } else {
              Icon(
                painter = painterResource(R.drawable.arrow_forward),
                contentDescription = null,
                tint = colors.inkMuted,
                modifier = Modifier.size(16.dp),
              )
            }
          }
        }
      }
    }
  }
}

private fun loadAutoEqCatalog(context: Context): List<AutoEqItem> {
  val cacheFile = File(context.cacheDir, AUTOEQ_CACHE_FILE)
  val legacyFile = File(context.filesDir, AUTOEQ_CACHE_FILE)
  val sourceFile =
    when {
      cacheFile.exists() && cacheFile.length() > 1024L -> cacheFile
      legacyFile.exists() && legacyFile.length() > 1024L -> {
        runCatching {
          legacyFile.copyTo(cacheFile, overwrite = true)
          legacyFile.delete()
        }
        cacheFile.takeIf { it.exists() } ?: legacyFile
      }
      else -> null
    }
  if (sourceFile != null && sourceFile.exists() && sourceFile.length() > 1024L) {
    runCatching { autoEqJson.decodeFromString<List<AutoEqItem>>(sourceFile.readText()) }
      .getOrNull()
      ?.takeIf { it.isNotEmpty() }
      ?.let { return it }
  }
  return runCatching {
    val jsonStr =
      context.resources.openRawResource(R.raw.autoeq_index).bufferedReader().use { it.readText() }
    autoEqJson.decodeFromString<List<AutoEqItem>>(jsonStr)
  }
    .onFailure { it.printStackTrace() }
    .getOrDefault(emptyList())
}

private fun refreshAutoEqCatalogFromGitHub(context: Context): List<AutoEqItem> {
  val conn =
    (URL(AUTOEQ_INDEX_URL).openConnection() as HttpURLConnection).apply {
      connectTimeout = 15_000
      readTimeout = 20_000
      requestMethod = "GET"
    }
  try {
    if (conn.responseCode !in 200..299) {
      error("HTTP ${conn.responseCode}")
    }
    val markdown = conn.inputStream.bufferedReader().use { it.readText() }
    val parsed =
      markdown
        .lineSequence()
        .mapNotNull { line ->
          val match = AUTOEQ_INDEX_ENTRY_REGEX.find(line) ?: return@mapNotNull null
          val name = match.groupValues[1].trim()
          val rawPath = match.groupValues[2].trim().replace(" ", "%20").removeSuffix("/")
          if (name.isBlank() || !rawPath.contains("/")) return@mapNotNull null
          AutoEqItem(name = name, path = rawPath)
        }
        .distinctBy { it.name to it.path }
        .toList()

    check(parsed.size >= 500) { "Catalog too small (${parsed.size})" }

    val cacheFile = File(context.cacheDir, AUTOEQ_CACHE_FILE)
    cacheFile.writeText(autoEqJson.encodeToString(parsed))
    runCatching { File(context.filesDir, AUTOEQ_CACHE_FILE).delete() }
    return parsed
  } finally {
    conn.disconnect()
  }
}

private fun fetchAndMapAutoEqGains(item: AutoEqItem): FloatArray {
  val nameEncoded = URLEncoder.encode(item.name, "UTF-8").replace("+", "%20")
  val url =
    "https://raw.githubusercontent.com/jaakkopasanen/AutoEq/master/results/${item.path}/${nameEncoded}%20GraphicEQ.txt"
  val conn =
    (URL(url).openConnection() as HttpURLConnection).apply {
      connectTimeout = 12_000
      readTimeout = 12_000
    }
  val response =
    try {
      if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
      conn.inputStream.bufferedReader().use { it.readText() }
    } finally {
      conn.disconnect()
    }
  Log.d("AutoEq", "Fetched ${response.length} bytes for ${item.name}")

  val parsedBands =
    response.replace("GraphicEQ: ", "").split(";").mapNotNull { entry ->
      val parts = entry.trim().split(" ").filter { it.isNotBlank() }
      if (parts.size < 2) return@mapNotNull null
      val freq = parts[0].toFloatOrNull()
      val gain = parts[1].toFloatOrNull()
      if (freq != null && gain != null) freq to gain else null
    }
  Log.d("AutoEq", "Parsed ${parsedBands.size} bands")

  val mappedGains =
    FloatArray(AUTO_EQ_TARGET_FREQUENCIES.size) { index ->
      val targetFreq = AUTO_EQ_TARGET_FREQUENCIES[index]
      val nearestDb = parsedBands.minByOrNull { abs(it.first - targetFreq) }?.second ?: 0f
      (nearestDb * 50f).coerceIn(-600f, 600f)
    }
  Log.d("AutoEq", "Mapped to 10 bands (x50): ${mappedGains.joinToString()}")
  return mappedGains
}
