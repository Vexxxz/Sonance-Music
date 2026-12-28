package vex.sonance.app.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import vex.sonance.app.R
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.rememberStageReducedMotion

@Composable
fun DefaultDialog(
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
  icon: (@Composable () -> Unit)? = null,
  title: (@Composable () -> Unit)? = null,
  buttons: (@Composable RowScope.() -> Unit)? = null,
  horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
      modifier = Modifier.padding(20.dp).widthIn(max = 440.dp).fillMaxWidth(),
      contentAlignment = Alignment.Center,
    ) {
      Box(
        modifier =
          Modifier
            .matchParentSize()
            .offset(x = 6.dp, y = 6.dp)
            .graphicsLayer {
              if (!reducedMotion) {
                rotationZ = -1.2f
              }
            }
            .clip(SonanceStageTokens.shapes.stageHero)
            .background(colors.accent.copy(alpha = 0.12f))
            .border(1.dp, colors.accent.copy(alpha = 0.28f), SonanceStageTokens.shapes.stageHero)
      )

      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = SonanceStageTokens.shapes.stageHero,
        color = colors.tray,
        border = BorderStroke(1.dp, colors.borderStrong),
        shadowElevation = 14.dp,
      ) {
        Column(
          horizontalAlignment = horizontalAlignment,
          modifier = modifier.padding(22.dp),
        ) {
          if (icon != null) {
            CompositionLocalProvider(LocalContentColor provides colors.accent) {
              Box(Modifier.align(Alignment.CenterHorizontally)) { icon() }
            }
            Spacer(Modifier.height(12.dp))
          }

          if (title != null) {
            CompositionLocalProvider(LocalContentColor provides colors.inkPrimary) {
              ProvideTextStyle(SonanceStageTokens.type.stageTitle) {
                Box(
                  Modifier.align(if (icon == null) Alignment.Start else Alignment.CenterHorizontally)
                ) {
                  title()
                }
              }
            }
            Spacer(Modifier.height(14.dp))
          }

          CompositionLocalProvider(LocalContentColor provides colors.inkPrimary) {
            ProvideTextStyle(SonanceStageTokens.type.body) {
              content()
            }
          }

          if (buttons != null) {
            Spacer(Modifier.height(20.dp))
            FlowRow(
              modifier = Modifier.align(Alignment.End),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              CompositionLocalProvider(LocalContentColor provides colors.accent) {
                ProvideTextStyle(value = SonanceStageTokens.type.labelStrong) { buttons() }
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionPromptDialog(
  title: String? = null,
  titleBar: @Composable (RowScope.() -> Unit)? = null,
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
  onReset: (() -> Unit)? = null,
  onCancel: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit = {},
) {
  val colors = SonanceStageTokens.colors
  DefaultDialog(
    onDismiss = onDismiss,
    title =
      if (titleBar != null) {
        { Row { titleBar() } }
      } else if (title != null) {
        {
          Text(
            text = title,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
            style = SonanceStageTokens.type.stageTitle,
            color = colors.inkPrimary,
          )
        }
      } else null,
    buttons = {
      if (onReset != null) {
        StageActionButton(
          label = stringResource(R.string.reset),
          onClick = { onReset() },
          tone = StageButtonTone.Secondary,
          minHeight = 40.dp,
          shape = SonanceStageTokens.shapes.tag,
        )
      }

      if (onCancel != null) {
        StageActionButton(
          label = stringResource(android.R.string.cancel),
          onClick = { onCancel() },
          tone = StageButtonTone.Ghost,
          minHeight = 40.dp,
          shape = SonanceStageTokens.shapes.tag,
        )
      }

      StageActionButton(
        label = stringResource(android.R.string.ok),
        onClick = { onConfirm() },
        tone = StageButtonTone.Primary,
        minHeight = 40.dp,
        shape = SonanceStageTokens.shapes.tag,
      )
    },
  ) {
    content()
  }
}

@Composable
fun ListDialog(
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
  color: Color = Color.Unspecified,
  title: (@Composable () -> Unit)? = null,
  content: LazyListScope.() -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val resolvedBg = if (color == Color.Unspecified) colors.tray else color

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier.padding(20.dp).widthIn(max = 440.dp).fillMaxWidth(),
      shape = SonanceStageTokens.shapes.stageHero,
      color = resolvedBg,
      border = BorderStroke(1.dp, colors.borderStrong),
      shadowElevation = 14.dp,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.imePadding(),
      ) {
        if (title != null) {
          CompositionLocalProvider(LocalContentColor provides colors.inkPrimary) {
            ProvideTextStyle(SonanceStageTokens.type.stageTitle) {
              Box(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 10.dp)
              ) {
                title()
              }
            }
          }
        }
        LazyColumn(
          contentPadding =
            PaddingValues(
              top = if (title != null) 4.dp else 20.dp,
              bottom = 20.dp,
            ),
          content = content,
        )
      }
    }
  }
}

@Composable
fun InfoLabel(text: String) {
  val colors = SonanceStageTokens.colors
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier =
      Modifier
        .fillMaxWidth()
        .padding(horizontal = 4.dp, vertical = 4.dp)
        .clip(SonanceStageTokens.shapes.control)
        .background(colors.elevated)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.control)
        .padding(horizontal = 12.dp, vertical = 9.dp),
  ) {
    Icon(
      painter = painterResource(id = R.drawable.info),
      contentDescription = null,
      tint = colors.accent,
    )
    Text(
      text = text,
      style = SonanceStageTokens.type.caption,
      color = colors.inkSecondary,
    )
  }
}

@Composable
fun TextFieldDialog(
  modifier: Modifier = Modifier,
  icon: (@Composable () -> Unit)? = null,
  title: (@Composable () -> Unit)? = null,
  initialTextFieldValue: TextFieldValue = TextFieldValue(),
  placeholder: @Composable (() -> Unit)? = null,
  singleLine: Boolean = true,
  autoFocus: Boolean = true,
  maxLines: Int = if (singleLine) 1 else 10,
  isInputValid: (String) -> Boolean = { it.isNotEmpty() },
  keyboardType: KeyboardType = KeyboardType.Text,
  onDone: (String) -> Unit = {},
  onReset: (() -> Unit)? = null,
  resetText: String? = null,
  textFields: List<Pair<String, TextFieldValue>>? = null,
  onTextFieldsChange: ((Int, TextFieldValue) -> Unit)? = null,
  onDoneMultiple: ((List<String>) -> Unit)? = null,
  onDismiss: () -> Unit,
  autoDismiss: Boolean = true,
  extraContent: (@Composable () -> Unit)? = null,
) {
  val legacyFieldState = remember { mutableStateOf(initialTextFieldValue) }
  val focusRequester = remember { FocusRequester() }

  LaunchedEffect(Unit) {
    if (autoFocus) {
      delay(220)
      runCatching { focusRequester.requestFocus() }
    }
  }

  val isValid =
    textFields?.all { isInputValid(it.second.text) }
      ?: isInputValid(legacyFieldState.value.text)

  DefaultDialog(
    onDismiss = onDismiss,
    modifier = modifier,
    icon = icon,
    title = title,
    buttons = {
      if (onReset != null) {
        StageActionButton(
          label = resetText ?: stringResource(R.string.clear),
          onClick = {
            if (autoDismiss) onDismiss()
            onReset()
          },
          tone = StageButtonTone.Secondary,
          minHeight = 40.dp,
          shape = SonanceStageTokens.shapes.tag,
        )
      }

      StageActionButton(
        label = stringResource(android.R.string.cancel),
        onClick = onDismiss,
        tone = StageButtonTone.Ghost,
        minHeight = 40.dp,
        shape = SonanceStageTokens.shapes.tag,
      )

      StageActionButton(
        label = stringResource(android.R.string.ok),
        enabled = isValid,
        disabledReason = if (!isValid) "Isi input terlebih dahulu" else null,
        onClick = {
          if (autoDismiss) onDismiss()
          if (textFields != null && onDoneMultiple != null) {
            onDoneMultiple(textFields.map { it.second.text })
          } else {
            onDone(legacyFieldState.value.text)
          }
        },
        tone = StageButtonTone.Primary,
        minHeight = 40.dp,
        shape = SonanceStageTokens.shapes.tag,
      )
    },
  ) {
    Column(
      modifier = Modifier.weight(weight = 1f, fill = false),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (textFields != null) {
        textFields.forEachIndexed { index, (label, value) ->
          StageInputField(
            value = value.text,
            onValueChange = { updated ->
              onTextFieldsChange?.invoke(
                index,
                TextFieldValue(text = updated, selection = androidx.compose.ui.text.TextRange(updated.length)),
              )
            },
            placeholder = label,
            singleLine = singleLine,
            errorText =
              if (value.text.isNotEmpty() && !isInputValid(value.text)) "Format belum sesuai" else null,
            keyboardOptions =
              KeyboardOptions(
                imeAction = if (singleLine) ImeAction.Done else ImeAction.None,
                keyboardType = keyboardType,
              ),
            keyboardActions =
              KeyboardActions(
                onDone = {
                  if (isValid && onDoneMultiple != null) {
                    onDoneMultiple(textFields.map { it.second.text })
                    if (autoDismiss) onDismiss()
                  }
                }
              ),
            modifier =
              Modifier
                .fillMaxWidth()
                .then(if (index == 0) Modifier.focusRequester(focusRequester) else Modifier),
          )
        }
      } else {
        StageInputField(
          value = legacyFieldState.value.text,
          onValueChange = { updated ->
            legacyFieldState.value =
              TextFieldValue(text = updated, selection = androidx.compose.ui.text.TextRange(updated.length))
          },
          placeholder = "",
          placeholderContent = placeholder,
          singleLine = singleLine,
          errorText =
            if (legacyFieldState.value.text.isNotEmpty() && !isInputValid(legacyFieldState.value.text)) {
              "Input tidak valid"
            } else {
              null
            },
          keyboardOptions =
            KeyboardOptions(
              imeAction = if (singleLine) ImeAction.Done else ImeAction.None,
              keyboardType = keyboardType,
            ),
          keyboardActions =
            KeyboardActions(
              onDone = {
                if (isValid) {
                  onDone(legacyFieldState.value.text)
                  if (autoDismiss) onDismiss()
                }
              }
            ),
          modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
        )
      }

      extraContent?.invoke()
    }
  }
}
