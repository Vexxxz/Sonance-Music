package echo.music.iad1tya.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.theme.SonanceShapes

@Composable
fun LibraryHeroHub(
  navController: NavController,
  showLiked: Boolean = true,
  showDownloaded: Boolean = true,
  showTop: Boolean = true,
  topSize: Any? = 50,
  showExported: Boolean = false,
  showBottom: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val palette = LocalSonancePalette.current

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // Hero Hub Cards (Side-by-Side)
    if (showLiked || showDownloaded) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (showLiked) {
          HeroCardItem(
            title = stringResource(R.string.liked),
            icon = R.drawable.favorite,
            accentColor = Color(0xFFF43F5E),
            onClick = { navController.navigate("auto_playlist/liked") },
            modifier = Modifier.weight(1f),
          )
        }
        if (showDownloaded) {
          HeroCardItem(
            title = stringResource(R.string.offline),
            icon = R.drawable.offline,
            accentColor = palette.accent,
            onClick = { navController.navigate("auto_playlist/downloaded") },
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

    // Tertiary Quick Strip (Horizontal Scroll for Secondary Actions: Top, Exported, Bottom)
    val hasTertiary = showTop || showExported || showBottom
    if (hasTertiary) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (showTop) {
          TertiaryCapsule(
            title = stringResource(R.string.my_top) + " $topSize",
            icon = R.drawable.trending_up,
            iconTint = Color(0xFFEAB308),
            onClick = { navController.navigate("top_playlist/$topSize") },
          )
        }
        if (showExported) {
          TertiaryCapsule(
            title = stringResource(R.string.action_exported),
            icon = R.drawable.download,
            iconTint = Color(0xFFF59E0B),
            onClick = { navController.navigate("auto_playlist/exported") },
          )
        }
        if (showBottom) {
          TertiaryCapsule(
            title = stringResource(R.string.my_bottom) + " 50",
            icon = R.drawable.trending_down,
            iconTint = Color(0xFFA855F7),
            onClick = { navController.navigate("bottom_playlist/50") },
          )
        }
      }
    }
  }
}

@Composable
private fun HeroCardItem(
  title: String,
  icon: Int,
  accentColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalSonancePalette.current

  Surface(
    shape = SonanceShapes.Card,
    color = palette.card,
    border = BorderStroke(1.dp, palette.border),
    modifier = modifier
      .height(68.dp)
      .reactiveTouchLoop(accentColor = accentColor)
      .clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier
          .size(38.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(accentColor.copy(alpha = 0.12f))
          .border(0.5.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          painter = painterResource(id = icon),
          contentDescription = null,
          tint = accentColor,
          modifier = Modifier.size(19.dp),
        )
      }

      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(
          fontWeight = FontWeight.SemiBold,
          fontSize = 15.sp,
        ),
        color = palette.textHigh,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun TertiaryCapsule(
  title: String,
  icon: Int,
  iconTint: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalSonancePalette.current

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = palette.card,
    border = BorderStroke(1.dp, palette.border),
    modifier = modifier
      .height(34.dp)
      .reactiveTouchLoop(accentColor = iconTint)
      .clickable(onClick = onClick),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
    ) {
      Icon(
        painter = painterResource(id = icon),
        contentDescription = null,
        tint = iconTint,
        modifier = Modifier.size(13.dp),
      )
      Text(
        text = title,
        style = MaterialTheme.typography.labelSmall.copy(
          fontWeight = FontWeight.SemiBold,
          fontSize = 11.5.sp,
        ),
        color = palette.textHigh,
        maxLines = 1,
        softWrap = false,
      )
    }
  }
}
