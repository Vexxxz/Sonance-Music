package vex.sonance.app.ui.screens

import android.content.res.Configuration.ORIENTATION_LANDSCAPE
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.R
import vex.sonance.app.ui.component.NavigationTitle
import vex.sonance.app.ui.component.StageTopHeader
import vex.sonance.app.ui.component.shimmer.ListItemPlaceHolder
import vex.sonance.app.ui.component.shimmer.ShimmerHost
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.viewmodels.MoodAndGenresViewModel
import vex.sonance.innertube.pages.MoodAndGenres

/** Displays categorized mood and genre tiles fetched from YouTube Music. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoodAndGenresScreen(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
  viewModel: MoodAndGenresViewModel = hiltViewModel(),
) {
  val colors = SonanceStageTokens.colors
  val itemsPerRow = if (LocalConfiguration.current.orientation == ORIENTATION_LANDSCAPE) 3 else 2
  val moodAndGenresList by viewModel.moodAndGenres.collectAsState()
  val bottomInset =
    LocalPlayerAwareWindowInsets.current
      .only(WindowInsetsSides.Bottom)
      .asPaddingValues()
      .calculateBottomPadding()

  Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

    LazyColumn(
      contentPadding = PaddingValues(top = 12.dp, bottom = bottomInset + 24.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier.fillMaxSize().statusBarsPadding(),
    ) {
      item(key = "mood_header") {
        StageTopHeader(
          kicker = "Discovery",
          title = stringResource(R.string.mood_and_genres),
          subtitle = "Pilih suasana musik atau genre",
          onBack = navController::navigateUp,
        )
      }

      if (moodAndGenresList == null) {
        item(key = "mood_and_genres_shimmer") {
          ShimmerHost(modifier = Modifier.animateItem()) {
            repeat(6) { ListItemPlaceHolder() }
          }
        }
      }

      moodAndGenresList?.forEachIndexed { index, category ->
        item(key = "mood_and_genres_section_$index") {
          MoodAndGenresSection(
            category = category,
            itemsPerRow = itemsPerRow,
            onItemClick = { item ->
              navController.navigate(
                "youtube_browse/${item.endpoint.browseId}?params=${item.endpoint.params}"
              )
            },
            modifier = Modifier.animateItem(),
          )
        }
      }
    }
  }
}

@Composable
private fun MoodAndGenresSection(
  category: MoodAndGenres,
  itemsPerRow: Int,
  onItemClick: (MoodAndGenres.Item) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth().widthIn(max = 860.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    NavigationTitle(title = category.title)
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = SonanceStageTokens.spacing.screenHorizontal),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      category.items.chunked(itemsPerRow).forEachIndexed { rowIdx, rowItems ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          rowItems.forEachIndexed { colIdx, item ->
            val useMirror = (rowIdx + colIdx) % 2 == 1
            MoodAndGenresButton(
              title = item.title,
              stripeColor = item.stripeColor,
              useMirrorShape = useMirror,
              onClick = { onItemClick(item) },
              modifier = Modifier.weight(1f),
            )
          }
          repeat(itemsPerRow - rowItems.size) { Spacer(Modifier.weight(1f)) }
        }
      }
    }
  }
}

@Composable
fun MoodAndGenresButton(
  title: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  stripeColor: Long? = null,
  useMirrorShape: Boolean = false,
) {
  val colors = SonanceStageTokens.colors
  val rawTint = stripeColor?.let { Color(it) }
  val accentTint =
    if (rawTint != null && rawTint.alpha > 0.05f) rawTint else colors.accent
  val cardShape =
    if (useMirrorShape) SonanceStageTokens.shapes.sleeveMirror
    else SonanceStageTokens.shapes.sleeve

  Box(
    modifier =
      modifier
        .height(MoodAndGenresButtonHeight + 12.dp)
        .clip(cardShape)
        .background(
          Brush.linearGradient(
            colors =
              listOf(
                accentTint.copy(alpha = 0.24f),
                colors.elevated,
                colors.sleeve,
              )
          )
        )
        .border(1.dp, colors.border.copy(alpha = 0.72f), cardShape)
        .clickable(role = Role.Button, onClick = onClick)
  ) {
    Box(
      modifier =
        Modifier
          .align(Alignment.TopEnd)
          .offset(x = 12.dp, y = (-12).dp)
          .size(50.dp)
          .clip(CircleShape)
          .background(accentTint.copy(alpha = 0.16f))
    )

    Row(
      modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier =
          Modifier
            .width(4.dp)
            .height(26.dp)
            .clip(CircleShape)
            .background(accentTint)
      )
      Text(
        text = title,
        style = SonanceStageTokens.type.labelStrong.copy(fontSize = 13.5.sp),
        color = colors.inkPrimary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      Icon(
        painter = painterResource(R.drawable.arrow_forward),
        contentDescription = null,
        tint = colors.inkSecondary,
        modifier = Modifier.size(14.dp),
      )
    }
  }
}

val MoodAndGenresButtonHeight = 48.dp
