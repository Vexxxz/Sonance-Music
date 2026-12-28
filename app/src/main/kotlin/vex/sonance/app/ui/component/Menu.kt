package vex.sonance.app.ui.component

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CardColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import vex.sonance.app.ui.theme.SonanceStageTokens

@Composable
fun Material3MenuGroup(items: List<Material3MenuItemData>, modifier: Modifier = Modifier) {
  val colors = SonanceStageTokens.colors
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    items.forEach { item ->
      val shape = SonanceStageTokens.shapes.row
      val resolvedContainer =
        item.cardColors?.containerColor?.takeIf { it != Color.Unspecified } ?: colors.sleeve
      val resolvedContent =
        item.cardColors?.contentColor?.takeIf { it != Color.Unspecified } ?: colors.inkPrimary

      val content =
        @Composable {
          if (item.customComposable != null) {
            item.customComposable.invoke()
          } else {
            Material3MenuItemRow(item = item)
          }
        }

      Box(
        modifier =
          Modifier.fillMaxWidth()
            .animateContentSize()
            .clip(shape)
            .background(resolvedContainer)
            .border(1.dp, colors.border, shape)
            .let { mod -> if (item.onClick != null) mod.clickable(onClick = item.onClick) else mod }
      ) {
        CompositionLocalProvider(LocalContentColor provides resolvedContent) {
          content()
        }
      }
    }
  }
}

@Composable
private fun Material3MenuItemRow(item: Material3MenuItemData) {
  val colors = SonanceStageTokens.colors
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    item.icon?.let { icon ->
      CompositionLocalProvider(LocalContentColor provides colors.accent) {
        icon()
      }
      Spacer(modifier = Modifier.width(14.dp))
    }

    Column(modifier = Modifier.weight(1f)) {
      ProvideTextStyle(SonanceStageTokens.type.labelStrong.copy(color = colors.inkPrimary)) {
        item.title?.invoke()
      }

      item.description?.let { desc ->
        Spacer(modifier = Modifier.height(2.dp))
        ProvideTextStyle(SonanceStageTokens.type.caption.copy(color = colors.inkSecondary)) {
          desc()
        }
      }
    }

    item.trailingContent?.let { trailing ->
      Spacer(modifier = Modifier.width(8.dp))
      trailing()
    }
  }
}

data class Material3MenuItemData(
  val icon: (@Composable () -> Unit)? = null,
  val title: (@Composable () -> Unit)? = null,
  val description: (@Composable () -> Unit)? = null,
  val onClick: (() -> Unit)? = null,
  val cardColors: CardColors? = null,
  val trailingContent: (@Composable () -> Unit)? = null,
  val customComposable: (@Composable () -> Unit)? = null,
)
