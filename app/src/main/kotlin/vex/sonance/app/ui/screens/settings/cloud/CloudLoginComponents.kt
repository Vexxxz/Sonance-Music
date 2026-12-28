/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.ui.screens.settings.cloud

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import vex.sonance.app.R
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageFilterKeyChip
import vex.sonance.app.ui.component.StageInputField
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.component.StageStatusStrip
import vex.sonance.app.ui.theme.SonanceStageTokens

/** Shared credential form scaffold for self-hosted cloud audio providers (Jellyfin, Navidrome). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CloudServerLoginForm(
  navController: NavController,
  topBarTitle: String,
  headline: String,
  subtitle: String,
  urlLabel: String,
  urlPlaceholder: String,
  defaultScheme: String,
  requirePassword: Boolean,
  missingFieldsMessage: String,
  connectingLabel: String,
  connectLabel: String,
  isLoading: Boolean,
  errorMessage: String?,
  onClearError: () -> Unit,
  onValidationError: (String) -> Unit,
  onSubmit: (normalizedUrl: String, username: String, password: String) -> Unit,
  headerIcon: @Composable ColumnScope.() -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val focusManager = LocalFocusManager.current
  var serverUrl by remember { mutableStateOf("") }
  var username by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var isPasswordVisible by remember { mutableStateOf(false) }

  StageSettingsScaffold(
    kicker = "Self-Hosted Audio",
    title = topBarTitle,
    navController = navController,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .clip(SonanceStageTokens.shapes.sleeve)
          .background(colors.tray)
          .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.sleeve)
          .padding(18.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      headerIcon()

      Text(
        text = headline,
        style = SonanceStageTokens.type.stageDisplay,
        color = colors.inkPrimary,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = subtitle,
        style = SonanceStageTokens.type.body,
        color = colors.inkSecondary,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(20.dp))

      Text(
        text = urlLabel.uppercase(),
        style = SonanceStageTokens.type.microTag,
        color = colors.inkMuted,
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
      )
      StageInputField(
        value = serverUrl,
        onValueChange = {
          serverUrl = it
          onClearError()
        },
        placeholder = urlPlaceholder,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
        leadingIcon = {
          Icon(
            painterResource(R.drawable.globe),
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(18.dp),
          )
        },
      )

      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        for (scheme in listOf("https://", "http://")) {
          StageFilterKeyChip(
            label = "Add $scheme",
            selected = serverUrl.startsWith(scheme),
            onClick = { if (!serverUrl.startsWith("http")) serverUrl = "$scheme$serverUrl" },
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      Text(
        text = "USERNAME",
        style = SonanceStageTokens.type.microTag,
        color = colors.inkMuted,
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
      )
      StageInputField(
        value = username,
        onValueChange = {
          username = it
          onClearError()
        },
        placeholder = "Username",
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        leadingIcon = {
          Icon(
            painterResource(R.drawable.person),
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(18.dp),
          )
        },
      )

      Spacer(modifier = Modifier.height(14.dp))

      Text(
        text = "PASSWORD",
        style = SonanceStageTokens.type.microTag,
        color = colors.inkMuted,
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
      )
      CloudPasswordField(
        value = password,
        onValueChange = {
          password = it
          onClearError()
        },
        isPasswordVisible = isPasswordVisible,
        onToggleVisibility = { isPasswordVisible = !isPasswordVisible },
        onDone = { focusManager.clearFocus() },
      )

      if (errorMessage != null) {
        Spacer(modifier = Modifier.height(14.dp))
        StageStatusStrip(
          message = errorMessage,
          isError = true,
          onDismiss = onClearError,
        )
      }

      Spacer(modifier = Modifier.height(20.dp))

      StageActionButton(
        label = if (isLoading) connectingLabel else connectLabel,
        onClick = {
          val invalid =
            serverUrl.isBlank() || username.isBlank() || (requirePassword && password.isBlank())
          if (invalid) {
            onValidationError(missingFieldsMessage)
            return@StageActionButton
          }
          val normalizedUrl =
            if (!serverUrl.startsWith("http://") && !serverUrl.startsWith("https://")) {
              "$defaultScheme$serverUrl"
            } else {
              serverUrl
            }
          onSubmit(normalizedUrl, username, password)
        },
        enabled = !isLoading,
        modifier = Modifier.fillMaxWidth(),
        tone = StageButtonTone.Primary,
        leading =
          if (isLoading) {
            {
              CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = colors.onAccent,
                strokeWidth = 2.dp,
              )
            }
          } else null,
      )
    }
  }
}

@Composable
private fun CloudPasswordField(
  value: String,
  onValueChange: (String) -> Unit,
  isPasswordVisible: Boolean,
  onToggleVisibility: () -> Unit,
  onDone: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(SonanceStageTokens.shapes.control)
        .background(colors.elevated)
        .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.control)
        .padding(horizontal = 14.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Icon(
      painterResource(R.drawable.lock),
      contentDescription = null,
      tint = colors.accent,
      modifier = Modifier.size(18.dp),
    )
    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
      if (value.isEmpty()) {
        Text(
          text = "Password",
          style = SonanceStageTokens.type.body,
          color = colors.inkMuted,
        )
      }
      BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = SonanceStageTokens.type.body.copy(color = colors.inkPrimary),
        cursorBrush = SolidColor(colors.accent),
        visualTransformation =
          if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions =
          KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier.fillMaxWidth(),
      )
    }
    StageKeyButton(
      onClick = onToggleVisibility,
      size = 30.dp,
    ) {
      Icon(
        painter =
          painterResource(
            if (isPasswordVisible) R.drawable.visibility else R.drawable.visibility_off
          ),
        contentDescription = if (isPasswordVisible) "Hide password" else "Show password",
        modifier = Modifier.size(16.dp),
      )
    }
  }
}
