package vex.sonance.app.ui.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import vex.sonance.app.R

private val CornerRadiusPresets = listOf(0f, 8f, 16f, 24f, 32f, 40f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThumbnailCornerRadiusModal(
  initialRadius: Float,
  onDismiss: () -> Unit,
  onRadiusSelected: (Float) -> Unit,
) {
  var thumbnailCornerRadius by remember { mutableFloatStateOf(initialRadius) }
  var customValue by remember { mutableStateOf("") }
  var isCustomSelected by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    isCustomSelected = initialRadius !in CornerRadiusPresets
    if (isCustomSelected) {
      customValue = initialRadius.roundToInt().toString()
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        dismissOnBackPress = true,
        dismissOnClickOutside = true,
        usePlatformDefaultWidth = false,
      ),
  ) {
    BoxWithConstraints {
      val dialogWidth =
        when {
          maxWidth > 840.dp -> 0.5f
          maxWidth > 600.dp -> 0.7f
          else -> 0.95f
        }

      Surface(
        modifier =
          Modifier.fillMaxWidth(dialogWidth).wrapContentHeight().clip(RoundedCornerShape(30.dp)),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Spacer(modifier = Modifier.height(16.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            ThumbnailRadiusPreview(cornerRadiusDp = thumbnailCornerRadius)

            ChipsGrid(
              modifier = Modifier.weight(1f),
              values = CornerRadiusPresets,
              selectedValue = if (isCustomSelected) null else thumbnailCornerRadius,
              onValueSelected = { value ->
                thumbnailCornerRadius = value
                isCustomSelected = false
              },
            )
          }

          Spacer(modifier = Modifier.height(24.dp))

          CustomRadiusInputRow(
            isCustomSelected = isCustomSelected,
            customValue = customValue,
            onSelectCustom = {
              isCustomSelected = true
              if (customValue.isEmpty()) {
                customValue = thumbnailCornerRadius.roundToInt().toString()
              }
            },
            onCustomValueChange = { newValue ->
              if (newValue.isEmpty() || newValue.all(Char::isDigit)) {
                customValue = newValue
                newValue.toIntOrNull()?.let { intValue ->
                  thumbnailCornerRadius = minOf(intValue, 45).toFloat()
                  isCustomSelected = true
                }
              }
            },
          )

          Spacer(modifier = Modifier.height(24.dp))

          Column(modifier = Modifier.fillMaxWidth()) {
            Text(
              text = "Or adjust Radius",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "0",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Slider(
                value = thumbnailCornerRadius,
                onValueChange = { newValue ->
                  thumbnailCornerRadius = newValue
                  customValue = newValue.roundToInt().toString()
                  isCustomSelected = newValue !in CornerRadiusPresets
                },
                valueRange = 0f..45f,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                colors =
                  SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                  ),
              )
              Text(
                text = "45",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              text = "Corner Radius: ${thumbnailCornerRadius.roundToInt()}dp",
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
              textAlign = TextAlign.Center,
              color = MaterialTheme.colorScheme.primary,
            )
          }

          Spacer(modifier = Modifier.height(24.dp))
          HorizontalDivider(
            modifier = Modifier.fillMaxWidth(),
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
          )
          Spacer(modifier = Modifier.height(16.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            TextButton(
              onClick = {
                thumbnailCornerRadius = 3f
                customValue = "3"
                isCustomSelected = true
              },
              modifier = Modifier.heightIn(min = 48.dp),
            ) {
              Text(
                text = stringResource(id = R.string.reset),
                style = MaterialTheme.typography.labelLarge,
              )
            }

            Spacer(modifier = Modifier.weight(1f))

            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
              Text(
                text = stringResource(id = android.R.string.cancel),
                style = MaterialTheme.typography.labelLarge,
              )
            }

            Button(
              onClick = {
                CoroutineScope(Dispatchers.IO).launch { onRadiusSelected(thumbnailCornerRadius) }
              },
              modifier = Modifier.heightIn(min = 48.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
              Text(
                text = stringResource(id = android.R.string.ok),
                style = MaterialTheme.typography.labelLarge,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ThumbnailRadiusPreview(cornerRadiusDp: Float) {
  val shape = RoundedCornerShape(cornerRadiusDp.dp)
  Box(
    modifier =
      Modifier.size(160.dp)
        .clip(shape)
        .background(MaterialTheme.colorScheme.surface)
        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), shape),
    contentAlignment = Alignment.Center,
  ) {
    Image(
      painter = painterResource(R.drawable.weeknd),
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize().padding(16.dp),
    )
    Box(
      modifier =
        Modifier.align(Alignment.BottomCenter)
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
          .padding(vertical = 8.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = "${cornerRadiusDp.roundToInt()}dp",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.Bold,
      )
    }
  }
}

@Composable
private fun CustomRadiusInputRow(
  isCustomSelected: Boolean,
  customValue: String,
  onSelectCustom: () -> Unit,
  onCustomValueChange: (String) -> Unit,
) {
  Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    FilterChip(
      selected = isCustomSelected,
      onClick = onSelectCustom,
      label = { Text(text = "Custom", style = MaterialTheme.typography.bodyMedium) },
      colors =
        FilterChipDefaults.filterChipColors(
          selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
          selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    )
    Spacer(modifier = Modifier.width(12.dp))
    OutlinedTextField(
      value = customValue,
      onValueChange = onCustomValueChange,
      modifier = Modifier.weight(1f).height(62.dp),
      enabled = isCustomSelected,
      label = { Text(text = "Value", style = MaterialTheme.typography.bodyMedium) },
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
      trailingIcon = {
        Text(
          text = "dp",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      },
      shape = MaterialTheme.shapes.small,
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChipsGrid(
  modifier: Modifier = Modifier,
  values: List<Float>,
  selectedValue: Float?,
  onValueSelected: (Float) -> Unit,
) {
  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    values.chunked(2).forEach { rowValues ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        rowValues.forEachIndexed { index, value ->
          FilterChip(
            selected = selectedValue == value,
            onClick = { onValueSelected(value) },
            label = {
              Text(text = "${value.roundToInt()}", style = MaterialTheme.typography.bodyMedium)
            },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
          )
          if (index < rowValues.lastIndex) {
            Spacer(modifier = Modifier.width(8.dp))
          }
        }
      }
    }
  }
}
