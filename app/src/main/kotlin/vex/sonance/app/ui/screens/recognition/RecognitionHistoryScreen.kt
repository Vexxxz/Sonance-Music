package vex.sonance.app.ui.screens.recognition

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import java.net.URLEncoder
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.R
import vex.sonance.app.db.entities.RecognitionHistory
import vex.sonance.app.ui.component.StageInputField
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.component.StageTopHeader
import vex.sonance.app.ui.component.StageUndoBar
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground

private sealed interface PendingHistoryRemoval {
  data object ClearAll : PendingHistoryRemoval
  data class Single(val item: RecognitionHistory) : PendingHistoryRemoval
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun RecognitionHistoryScreen(navController: NavController) {
  val colors = SonanceStageTokens.colors
  val database = LocalDatabase.current
  val coroutineScope = rememberCoroutineScope()

  val historyItems by database.recognitionHistory().collectAsState(initial = emptyList())
  var pendingRemoval by remember { mutableStateOf<PendingHistoryRemoval?>(null) }
  var query by
    rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }

  val visibleItems =
    remember(historyItems, pendingRemoval) {
      when (val rem = pendingRemoval) {
        is PendingHistoryRemoval.ClearAll -> emptyList()
        is PendingHistoryRemoval.Single -> historyItems.filter { it.id != rem.item.id }
        null -> historyItems
      }
    }

  val filteredItems =
    remember(visibleItems, query) {
      if (query.text.isEmpty()) visibleItems
      else
        visibleItems.filter { item ->
          item.title.contains(query.text, ignoreCase = true) ||
            item.artist.contains(query.text, ignoreCase = true)
        }
    }

  val groupedItems = remember(filteredItems) { groupRecognitionHistory(filteredItems) }

  fun commitPendingRemoval(action: PendingHistoryRemoval?) {
    when (action) {
      is PendingHistoryRemoval.ClearAll ->
        coroutineScope.launch(Dispatchers.IO) { database.query { clearRecognitionHistory() } }
      is PendingHistoryRemoval.Single ->
        coroutineScope.launch(Dispatchers.IO) {
          database.query { deleteRecognitionHistoryById(action.item.id) }
        }
      null -> Unit
    }
  }

  val topPad =
    WindowInsets.systemBars.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding()
  val bottomPad =
    LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()

  Scaffold(
    containerColor = colors.canvas,
    topBar = {
      StageTopHeader(
        kicker = "RIWAYAT",
        title = stringResource(R.string.recognition_history),
        onBack = { navController.navigateUp() },
        actions = {
          if (visibleItems.isNotEmpty()) {
            StageKeyButton(
              contentDescription = stringResource(R.string.clear_recognition_history),
              onClick = { pendingRemoval = PendingHistoryRemoval.ClearAll },
              size = 42.dp,
              shape = SonanceStageTokens.shapes.control,
            ) {
              Icon(
                painter = painterResource(R.drawable.clear_all),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        },
        modifier = Modifier.padding(top = topPad + 8.dp, bottom = 6.dp),
      )
    },
  ) { paddingValues ->
    Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
      ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

      Column(modifier = Modifier.fillMaxSize()) {
        StageInputField(
          value = query.text,
          onValueChange = { query = TextFieldValue(it) },
          placeholder = stringResource(R.string.search),
          leadingIcon = {
            Icon(
              painter = painterResource(R.drawable.search),
              contentDescription = null,
              tint = colors.accent,
              modifier = Modifier.size(18.dp),
            )
          },
          trailingIcon =
            if (query.text.isNotEmpty()) {
              {
                StageKeyButton(
                  contentDescription = "Clear",
                  onClick = { query = TextFieldValue("") },
                  size = 30.dp,
                  shape = SonanceStageTokens.shapes.tag,
                ) {
                  Icon(
                    painter = painterResource(R.drawable.close),
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                  )
                }
              }
            } else null,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
        )

        when {
          visibleItems.isEmpty() ->
            RecognitionEmptyPlaceholder(
              iconRes = R.drawable.history,
              message = "Belum ada riwayat deteksi lagu",
            )
          filteredItems.isEmpty() ->
            RecognitionEmptyPlaceholder(
              iconRes = R.drawable.search,
              message = "Tidak ada hasil untuk \"${query.text}\"",
            )
          else -> {
            LazyColumn(
              modifier = Modifier.fillMaxSize(),
              contentPadding =
                PaddingValues(
                  start = 18.dp,
                  end = 18.dp,
                  top = 6.dp,
                  bottom = bottomPad + 96.dp,
                ),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              if (query.text.isEmpty()) {
                groupedItems.forEach { (label, groupItems) ->
                  stickyHeader(key = "header_$label") {
                    Surface(
                      color = colors.canvas.copy(alpha = 0.92f),
                      modifier = Modifier.fillMaxWidth(),
                    ) {
                      Text(
                        text = label.uppercase(),
                        style = SonanceStageTokens.type.microTag,
                        color = colors.accent,
                        modifier = Modifier.padding(vertical = 6.dp),
                      )
                    }
                  }
                  items(
                    items = groupItems,
                    key = { it.id },
                    contentType = { "recognition_item" },
                  ) { item ->
                    RecognitionHistoryItem(
                      item = item,
                      onClick = { navigateToSearchForTrack(navController, item) },
                      onDelete = { pendingRemoval = PendingHistoryRemoval.Single(item) },
                    )
                  }
                }
              } else {
                items(
                  items = filteredItems,
                  key = { it.id },
                  contentType = { "recognition_item" },
                ) { item ->
                  RecognitionHistoryItem(
                    item = item,
                    onClick = { navigateToSearchForTrack(navController, item) },
                    onDelete = { pendingRemoval = PendingHistoryRemoval.Single(item) },
                  )
                }
              }
            }
          }
        }
      }

      val undoText =
        when (val rem = pendingRemoval) {
          is PendingHistoryRemoval.ClearAll -> "Semua riwayat deteksi dihapus"
          is PendingHistoryRemoval.Single -> "'${rem.item.title}' dihapus"
          null -> ""
        }

      StageUndoBar(
        visible = pendingRemoval != null,
        message = undoText,
        durationMs = 4500L,
        onUndo = { pendingRemoval = null },
        onDismiss = {
          val toCommit = pendingRemoval
          pendingRemoval = null
          commitPendingRemoval(toCommit)
        },
        modifier =
          Modifier
            .align(Alignment.BottomCenter)
            .padding(start = 16.dp, end = 16.dp, bottom = bottomPad + 14.dp),
      )
    }
  }
}

@Composable
private fun RecognitionEmptyPlaceholder(iconRes: Int, message: String) {
  val colors = SonanceStageTokens.colors
  Box(
    modifier = Modifier.fillMaxSize().semantics { liveRegion = LiveRegionMode.Polite },
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.padding(24.dp),
    ) {
      Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        modifier = Modifier.size(54.dp),
        tint = colors.accent.copy(alpha = 0.65f),
      )
      Text(
        text = message,
        style = SonanceStageTokens.type.body,
        color = colors.inkSecondary,
      )
    }
  }
}

@Composable
private fun RecognitionHistoryItem(
  item: RecognitionHistory,
  onClick: () -> Unit,
  onDelete: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val dateFormatter = remember { DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm") }

  StageSurfaceRow(
    onClick = onClick,
    shape = SonanceStageTokens.shapes.sleeve,
  ) {
    AsyncImage(
      model = item.coverArtUrl,
      contentDescription = item.title,
      modifier =
        Modifier
          .size(56.dp)
          .clip(SonanceStageTokens.shapes.control)
          .border(1.dp, colors.border, SonanceStageTokens.shapes.control),
      contentScale = ContentScale.Crop,
    )
    Spacer(modifier = Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = item.title,
        style = SonanceStageTokens.type.labelStrong,
        color = colors.inkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = item.artist,
        style = SonanceStageTokens.type.caption,
        color = colors.inkSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = item.recognizedAt.format(dateFormatter),
        style = SonanceStageTokens.type.numericTabular,
        color = colors.inkMuted,
      )
    }
    StageKeyButton(
      contentDescription = stringResource(R.string.delete_from_history),
      onClick = onDelete,
      size = 38.dp,
      shape = SonanceStageTokens.shapes.tag,
    ) {
      Icon(
        painter = painterResource(R.drawable.delete),
        contentDescription = null,
        modifier = Modifier.size(17.dp),
      )
    }
  }
}

private fun groupRecognitionHistory(
  items: List<RecognitionHistory>
): Map<String, List<RecognitionHistory>> {
  val today = LocalDate.now()
  val monthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")
  return items.groupBy { item ->
    val date = item.recognizedAt.toLocalDate()
    when {
      date == today -> "Hari Ini"
      date == today.minusDays(1) -> "Kemarin"
      date >= today.minusDays(7) -> "Minggu Ini"
      else -> item.recognizedAt.format(monthFormatter)
    }
  }
}

private fun navigateToSearchForTrack(navController: NavController, item: RecognitionHistory) {
  val encoded = URLEncoder.encode("${item.title} ${item.artist}", "UTF-8")
  navController.navigate("search/$encoded")
}
