/*
 * Vendored from Kyant0/backdrop v2.0.0 (io.github.kyant0:backdrop)
 * https://github.com/Kyant0/backdrop — Copyright 2025 Kyant0, Apache License 2.0
 */
package vex.sonance.app.ui.component.backdrop.backdrops

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import vex.sonance.app.ui.component.backdrop.Backdrop

@Composable
fun rememberCombinedBackdrop(backdrop1: Backdrop, backdrop2: Backdrop): Backdrop =
  remember(backdrop1, backdrop2) { CombinedBackdrops(backdrop1, backdrop2) }

@Composable
fun rememberCombinedBackdrop(
  backdrop1: Backdrop,
  backdrop2: Backdrop,
  backdrop3: Backdrop,
): Backdrop =
  remember(backdrop1, backdrop2, backdrop3) { CombinedBackdrops(backdrop1, backdrop2, backdrop3) }

@Composable
fun rememberCombinedBackdrop(vararg backdrops: Backdrop): Backdrop =
  remember(*backdrops) { CombinedBackdrops(*backdrops) }

@Immutable
private class CombinedBackdrops(vararg val backdrops: Backdrop) : Backdrop {

  override val isCoordinatesDependent: Boolean = backdrops.any { it.isCoordinatesDependent }

  override fun DrawScope.drawBackdrop(
    density: Density,
    coordinates: LayoutCoordinates?,
    layerBlock: (GraphicsLayerScope.() -> Unit)?,
  ) {
    backdrops.forEach { backdrop ->
      with(backdrop) { drawBackdrop(density, coordinates, layerBlock) }
    }
  }
}
