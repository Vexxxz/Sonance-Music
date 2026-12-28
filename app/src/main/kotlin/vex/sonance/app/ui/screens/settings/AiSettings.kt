/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.ui.screens.settings

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import vex.sonance.app.R
import vex.sonance.app.api.DeepLService
import vex.sonance.app.api.OpenRouterService
import vex.sonance.app.constants.AiProviderKey
import vex.sonance.app.constants.AiRecommendationsKey
import vex.sonance.app.constants.AutoTranslateKey
import vex.sonance.app.constants.CreateFromTasteDailyKey
import vex.sonance.app.constants.DeeplApiKey
import vex.sonance.app.constants.DeeplFormalityKey
import vex.sonance.app.constants.LanguageCodeToName
import vex.sonance.app.constants.OpenRouterApiKey
import vex.sonance.app.constants.OpenRouterBaseUrlKey
import vex.sonance.app.constants.OpenRouterModelKey
import vex.sonance.app.constants.TranslateLanguageKey
import vex.sonance.app.constants.TranslateModeKey
import vex.sonance.app.lyrics.LyricsTranslationHelper
import vex.sonance.app.ui.component.DefaultDialog
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageSegmentedTabs
import vex.sonance.app.ui.component.StageSettingsChoiceDialog
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsNavRow
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.component.StageSettingsToggleRow
import vex.sonance.app.ui.component.StageStatusStrip
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.component.TextFieldDialog
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.rememberPreference

private const val DEFAULT_OPENROUTER_URL = "https://openrouter.ai/api/v1/chat/completions"

private val AI_PROVIDER_URLS =
  linkedMapOf(
    "OpenRouter" to DEFAULT_OPENROUTER_URL,
    "OpenAI" to "https://api.openai.com/v1/chat/completions",
    "API Route" to "https://global.api-route.com/v1/chat/completions",
    "Perplexity" to "https://api.perplexity.ai/chat/completions",
    "Claude" to "https://api.anthropic.com/v1/messages",
    "Gemini" to "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
    "XAi" to "https://api.x.ai/v1/chat/completions",
    "Mistral" to "https://api.mistral.ai/v1/chat/completions",
    "Nvidia" to "https://integrate.api.nvidia.com/v1/chat/completions",
    "OrcaRouter" to "https://api.orcarouter.ai/v1/chat/completions",
    "Groq" to "https://api.groq.com/openai/v1/chat/completions",
    "Opper" to "https://api.opper.ai/v3/compat/chat/completions",
    "Puter" to "https://api.puter.com/puterai/openai/v1/chat/completions",
    "DeepL" to "https://api.deepl.com/v2/translate",
    "Custom" to "",
  )

private val AI_PROVIDER_HELP_RES =
  linkedMapOf(
    "OpenRouter" to R.string.ai_provider_openrouter_help,
    "OpenAI" to R.string.ai_provider_openai_help,
    "API Route" to R.string.ai_provider_api_route_help,
    "Perplexity" to R.string.ai_provider_perplexity_help,
    "Claude" to R.string.ai_provider_claude_help,
    "Gemini" to R.string.ai_provider_gemini_help,
    "XAi" to R.string.ai_provider_xai_help,
    "Mistral" to R.string.ai_provider_mistral_help,
    "Nvidia" to R.string.ai_provider_nvidia_help,
    "OrcaRouter" to R.string.ai_provider_orcarouter_help,
    "Groq" to R.string.ai_provider_groq_help,
    "Opper" to R.string.ai_provider_opper_help,
    "Puter" to R.string.ai_provider_puter_help,
    "DeepL" to R.string.ai_provider_deepl_help,
  )

private val AI_PROVIDER_MODELS =
  mapOf(
    "OpenRouter" to
      listOf(
        "openrouter/free",
        "google/gemini-2.5-flash",
        "x-ai/grok-4.1-fast",
        "deepseek/deepseek-v3.1-terminus:exacto",
        "openai/gpt-4o-mini",
        "google/gemini-3-flash-preview",
      ),
    "OpenAI" to listOf("gpt-4o-mini", "gpt-4o", "gpt-4-turbo"),
    "API Route" to listOf("claude-fable-5-1"),
    "Claude" to
      listOf("claude-3-5-haiku-latest", "claude-3-5-sonnet-latest", "claude-3-opus-latest"),
    "Gemini" to
      listOf(
        "gemini-2.5-flash-lite",
        "gemini-2.5-flash",
        "gemini-2.5-pro",
        "gemini-2.0-flash",
        "gemini-1.5-flash",
        "gemini-3.5-flash",
        "gemini-3-flash",
        "gemini-3.1-flash-lite",
        "gemini-3.1-pro",
      ),
    "Perplexity" to listOf("sonar", "sonar-pro", "sonar-reasoning"),
    "XAi" to listOf("grok-4-1-fast", "grok-vision-beta"),
    "Mistral" to
      listOf(
        "mistral-large-latest",
        "mistral-medium-latest",
        "mistral-small-latest",
        "mistral-tiny-latest",
      ),
    "Nvidia" to
      listOf(
        "meta/llama-3.1-405b-instruct",
        "meta/llama-3.1-70b-instruct",
        "meta/llama-3.1-8b-instruct",
        "nvidia/nemotron-4-340b-instruct",
        "mistralai/mixtral-8x22b-instruct-v0.1",
      ),
    "OrcaRouter" to
      listOf(
        "meta-llama/llama-3.2-3b-instruct",
        "openai/gpt-4o-mini",
        "anthropic/claude-3-5-haiku",
        "google/gemini-2.5-flash",
      ),
    "Groq" to
      listOf(
        "llama-3.3-70b-versatile",
        "llama-3.1-8b-instant",
        "openai/gpt-oss-120b",
        "openai/gpt-oss-20b",
        "moonshotai/kimi-k2-instruct",
        "qwen/qwen3-32b",
        "gemma2-9b-it",
      ),
    "Opper" to
      listOf(
        "gpt-5.4-mini",
        "claude-sonnet-4-6",
        "gemini-3.8-flash",
        "deepseek-v4-pro",
        "mistral-large-2512",
      ),
    "Puter" to
      listOf(
        "gpt-4o-mini",
        "claude-3-5-sonnet-latest",
        "meta-llama/Meta-Llama-3.1-70B-Instruct-Turbo",
      ),
  )

private enum class AiDialog {
  PROVIDER,
  PROVIDER_HELP,
  LANGUAGE,
  OPENROUTER_KEY,
  DEEPL_KEY,
  BASE_URL,
  MODEL_PICKER,
  CUSTOM_MODEL,
}

/** Settings screen for AI lyrics translation providers, models, and music taste features. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiSettings(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
  highlightKey: String? = null,
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val highlightMatch = highlightKey?.lowercase()

  var aiProvider by rememberPreference(AiProviderKey, "OpenRouter")
  var openRouterApiKey by rememberPreference(OpenRouterApiKey, "")
  var openRouterBaseUrl by rememberPreference(OpenRouterBaseUrlKey, DEFAULT_OPENROUTER_URL)
  var openRouterModel by rememberPreference(OpenRouterModelKey, "openrouter/free")
  var deeplApiKey by rememberPreference(DeeplApiKey, "")
  var deeplFormality by rememberPreference(DeeplFormalityKey, "default")
  var translateLanguage by rememberPreference(TranslateLanguageKey, "en")

  var isTesting by rememberSaveable { mutableStateOf(false) }
  var testStatusMessage by rememberSaveable { mutableStateOf<String?>(null) }
  var testIsSuccess by rememberSaveable { mutableStateOf(false) }
  var activeDialog by rememberSaveable { mutableStateOf<AiDialog?>(null) }

  val commonModels = AI_PROVIDER_MODELS[aiProvider].orEmpty()

  AiSettingsDialogs(
    activeDialog = activeDialog,
    aiProvider = aiProvider,
    commonModels = commonModels,
    openRouterApiKey = openRouterApiKey,
    deeplApiKey = deeplApiKey,
    openRouterBaseUrl = openRouterBaseUrl,
    openRouterModel = openRouterModel,
    translateLanguage = translateLanguage,
    onDismiss = { activeDialog = null },
    onSelectProvider = { provider ->
      aiProvider = provider
      if (provider != "Custom" && provider != "DeepL") {
        openRouterBaseUrl = AI_PROVIDER_URLS[provider].orEmpty()
      }
      if (provider != "Custom") {
        openRouterModel = AI_PROVIDER_MODELS[provider].orEmpty().firstOrNull().orEmpty()
      }
      testStatusMessage = null
      activeDialog = null
    },
    onSaveOpenRouterKey = { openRouterApiKey = it },
    onSaveDeeplKey = { deeplApiKey = it },
    onSaveBaseUrl = { rawUrl ->
      val normalized = normalizeCustomAiUrl(rawUrl)
      if (normalized == null) {
        Toast.makeText(context, "URL endpoint tidak diizinkan", Toast.LENGTH_SHORT).show()
        false
      } else {
        openRouterBaseUrl = normalized
        true
      }
    },
    onSelectModel = { model ->
      openRouterModel = model
      activeDialog = null
    },
    onOpenCustomModel = { activeDialog = AiDialog.CUSTOM_MODEL },
    onSelectLanguage = { lang ->
      translateLanguage = lang
      activeDialog = null
    },
  )

  StageSettingsScaffold(
    kicker = stringResource(R.string.ai_provider),
    title = stringResource(R.string.ai_lyrics_translation),
    navController = navController,
    actions = {
      StageKeyButton(
        onClick = { activeDialog = AiDialog.PROVIDER_HELP },
        size = 38.dp,
      ) {
        Icon(
          painter = painterResource(R.drawable.info),
          contentDescription = stringResource(R.string.ai_provider_help),
          modifier = Modifier.size(18.dp),
        )
      }
    },
  ) {
    if (!testStatusMessage.isNullOrBlank()) {
      StageStatusStrip(
        message = testStatusMessage.orEmpty(),
        isError = !isTesting && !testIsSuccess,
        onDismiss = if (isTesting) null else ({ testStatusMessage = null }),
      )
    }

    AiProviderSection(
      aiProvider = aiProvider,
      openRouterBaseUrl = openRouterBaseUrl,
      openRouterApiKey = openRouterApiKey,
      openRouterModel = openRouterModel,
      deeplApiKey = deeplApiKey,
      deeplFormality = deeplFormality,
      onDeeplFormalityChange = { deeplFormality = it },
      isTesting = isTesting,
      testStatusMessage = testStatusMessage,
      testIsSuccess = testIsSuccess,
      highlightMatch = highlightMatch,
      onOpenProvider = { activeDialog = AiDialog.PROVIDER },
      onOpenBaseUrl = { activeDialog = AiDialog.BASE_URL },
      onOpenDeeplKey = { activeDialog = AiDialog.DEEPL_KEY },
      onOpenApiKey = { activeDialog = AiDialog.OPENROUTER_KEY },
      onOpenModel = {
        activeDialog =
          if (aiProvider == "Custom" || commonModels.isEmpty()) AiDialog.CUSTOM_MODEL
          else AiDialog.MODEL_PICKER
      },
      onTestConnection = {
        if (isTesting) return@AiProviderSection
        isTesting = true
        testStatusMessage = context.getString(R.string.ai_contacting, aiProvider)
        coroutineScope.launch {
          val (ok, message) =
            runAiConnectionTest(
              context = context,
              provider = aiProvider,
              deeplApiKey = deeplApiKey,
              openRouterApiKey = openRouterApiKey,
              openRouterBaseUrl = openRouterBaseUrl,
              openRouterModel = openRouterModel,
            )
          isTesting = false
          testIsSuccess = ok
          testStatusMessage = message
        }
      },
    )

    AiTranslationSection(
      translateLanguage = translateLanguage,
      onOpenLanguagePicker = { activeDialog = AiDialog.LANGUAGE },
    )

    AiRecommendationsSection()
  }
}

@Composable
private fun AiProviderSection(
  aiProvider: String,
  openRouterBaseUrl: String,
  openRouterApiKey: String,
  openRouterModel: String,
  deeplApiKey: String,
  deeplFormality: String,
  onDeeplFormalityChange: (String) -> Unit,
  isTesting: Boolean,
  testStatusMessage: String?,
  testIsSuccess: Boolean,
  highlightMatch: String?,
  onOpenProvider: () -> Unit,
  onOpenBaseUrl: () -> Unit,
  onOpenDeeplKey: () -> Unit,
  onOpenApiKey: () -> Unit,
  onOpenModel: () -> Unit,
  onTestConnection: () -> Unit,
) {
  val colors = SonanceStageTokens.colors

  StageSettingsGroup(title = stringResource(R.string.ai_provider), badge = aiProvider) {
    StageSettingsNavRow(
      iconRes = R.drawable.explore_outlined,
      title = stringResource(R.string.ai_provider),
      subtitle = stringResource(R.string.ai_provider_choose_desc),
      valueBadge = aiProvider,
      selected = highlightMatch?.contains("provider") == true,
      onClick = onOpenProvider,
    )
    if (aiProvider == "Custom") {
      StageSettingsNavRow(
        iconRes = R.drawable.link,
        title = stringResource(R.string.ai_base_url),
        subtitle = openRouterBaseUrl.ifBlank { stringResource(R.string.not_set) },
        onClick = onOpenBaseUrl,
      )
    }
    if (aiProvider == "DeepL") {
      StageSettingsNavRow(
        iconRes = R.drawable.key,
        title = "DeepL ${stringResource(R.string.ai_api_key)}",
        valueBadge =
          if (deeplApiKey.isNotEmpty()) stringResource(R.string.status_filled)
          else stringResource(R.string.not_set),
        onClick = onOpenDeeplKey,
      )
      val formalityOptions =
        listOf(
          "default" to stringResource(R.string.ai_deepl_formality_default),
          "more" to stringResource(R.string.ai_deepl_formality_more),
          "less" to stringResource(R.string.ai_deepl_formality_less),
        )
      val formalityMap = formalityOptions.toMap()
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .clip(SonanceStageTokens.shapes.row)
            .background(colors.sleeve)
            .border(1.dp, colors.border, SonanceStageTokens.shapes.row)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = stringResource(R.string.ai_deepl_formality),
          style = SonanceStageTokens.type.labelStrong,
          color = colors.inkPrimary,
        )
        StageSegmentedTabs(
          items = formalityOptions.map { it.first },
          selectedItem = deeplFormality,
          onSelect = onDeeplFormalityChange,
          labelProvider = { formalityMap[it].orEmpty() },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    } else {
      StageSettingsNavRow(
        iconRes = R.drawable.key,
        title = stringResource(R.string.ai_api_key),
        valueBadge =
          if (openRouterApiKey.isNotEmpty()) stringResource(R.string.status_filled)
          else stringResource(R.string.not_set),
        selected = highlightMatch?.contains("api") == true,
        onClick = onOpenApiKey,
      )
      StageSettingsNavRow(
        iconRes = R.drawable.discover_tune,
        title = stringResource(R.string.ai_model),
        subtitle = openRouterModel.ifBlank { stringResource(R.string.not_set) },
        onClick = onOpenModel,
      )
    }

    StageSurfaceRow(
      onClick = onTestConnection,
      enabled = !isTesting,
    ) {
      Icon(
        painter = painterResource(R.drawable.network_node),
        contentDescription = null,
        tint = colors.accent,
        modifier = Modifier.size(20.dp),
      )
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text =
            if (isTesting) stringResource(R.string.ai_testing_connection)
            else stringResource(R.string.ai_test_connection),
          style = SonanceStageTokens.type.labelStrong,
          color = colors.inkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = testStatusMessage ?: stringResource(R.string.ai_test_connection_desc),
          style = SonanceStageTokens.type.caption,
          color =
            when {
              testStatusMessage != null && !isTesting && !testIsSuccess -> colors.error
              testStatusMessage != null && !isTesting && testIsSuccess -> colors.success
              else -> colors.inkSecondary
            },
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(Modifier.width(8.dp))
      if (isTesting) {
        CircularProgressIndicator(
          modifier = Modifier.size(18.dp),
          strokeWidth = 2.dp,
          color = colors.accent,
        )
      } else {
        StageActionButton(
          label =
            when {
              testStatusMessage != null && testIsSuccess -> stringResource(R.string.ai_test_ok)
              testStatusMessage != null -> stringResource(R.string.ai_test_fail)
              else -> stringResource(R.string.ai_test_action)
            },
          onClick = onTestConnection,
          tone =
            when {
              testStatusMessage != null && !testIsSuccess -> StageButtonTone.Danger
              testStatusMessage != null && testIsSuccess -> StageButtonTone.Secondary
              else -> StageButtonTone.Primary
            },
        )
      }
    }
  }
}

@Composable
private fun AiTranslationSection(
  translateLanguage: String,
  onOpenLanguagePicker: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  var translateMode by rememberPreference(TranslateModeKey, "Literal")
  var autoTranslate by rememberPreference(AutoTranslateKey, false)
  val modeOptions =
    listOf(
      "Literal" to stringResource(R.string.ai_translation_literal),
      "Transcribed" to stringResource(R.string.ai_translation_transcribed),
    )
  val modeMap = modeOptions.toMap()

  StageSettingsGroup(title = stringResource(R.string.ai_translation_mode)) {
    StageSettingsNavRow(
      iconRes = R.drawable.language,
      title = stringResource(R.string.ai_target_language),
      valueBadge = LanguageCodeToName[translateLanguage] ?: translateLanguage,
      onClick = onOpenLanguagePicker,
    )
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .clip(SonanceStageTokens.shapes.row)
          .background(colors.sleeve)
          .border(1.dp, colors.border, SonanceStageTokens.shapes.row)
          .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = stringResource(R.string.ai_translation_mode),
        style = SonanceStageTokens.type.labelStrong,
        color = colors.inkPrimary,
      )
      StageSegmentedTabs(
        items = modeOptions.map { it.first },
        selectedItem = translateMode,
        onSelect = { translateMode = it },
        labelProvider = { modeMap[it].orEmpty() },
        modifier = Modifier.fillMaxWidth(),
      )
    }
    StageSettingsToggleRow(
      iconRes = R.drawable.lyrics,
      title = stringResource(R.string.ai_auto_translate),
      subtitle = stringResource(R.string.ai_auto_translate_desc),
      checked = autoTranslate,
      onCheckedChange = { autoTranslate = it },
    )
  }
}

@Composable
private fun AiRecommendationsSection() {
  var aiRecommendations by rememberPreference(AiRecommendationsKey, false)
  var createFromTasteDaily by rememberPreference(CreateFromTasteDailyKey, false)

  StageSettingsGroup(title = stringResource(R.string.ai_recommendations)) {
    StageSettingsToggleRow(
      iconRes = R.drawable.similar,
      title = stringResource(R.string.ai_recommendations),
      subtitle = stringResource(R.string.ai_recommendations_desc),
      checked = aiRecommendations,
      onCheckedChange = { aiRecommendations = it },
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.queue_music,
      title = stringResource(R.string.ai_daily_taste_playlist),
      subtitle = stringResource(R.string.ai_daily_taste_playlist_desc),
      checked = createFromTasteDaily,
      onCheckedChange = { createFromTasteDaily = it },
    )
  }
}

@Composable
private fun AiSettingsDialogs(
  activeDialog: AiDialog?,
  aiProvider: String,
  commonModels: List<String>,
  openRouterApiKey: String,
  deeplApiKey: String,
  openRouterBaseUrl: String,
  openRouterModel: String,
  translateLanguage: String,
  onDismiss: () -> Unit,
  onSelectProvider: (String) -> Unit,
  onSaveOpenRouterKey: (String) -> Unit,
  onSaveDeeplKey: (String) -> Unit,
  onSaveBaseUrl: (String) -> Boolean,
  onSelectModel: (String) -> Unit,
  onOpenCustomModel: () -> Unit,
  onSelectLanguage: (String) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  when (activeDialog) {
    AiDialog.PROVIDER_HELP ->
      DefaultDialog(
        onDismiss = onDismiss,
        icon = {
          Icon(
            painterResource(R.drawable.info),
            contentDescription = null,
            tint = colors.accent,
          )
        },
        title = {
          Text(
            text = stringResource(R.string.ai_provider_help),
            style = SonanceStageTokens.type.title.copy(fontSize = 18.sp),
            color = colors.inkPrimary,
          )
        },
        buttons = {
          StageActionButton(
            label = stringResource(android.R.string.ok),
            onClick = onDismiss,
            tone = StageButtonTone.Primary,
          )
        },
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          AI_PROVIDER_HELP_RES.forEach { (provider, stringRes) ->
            val help = stringResource(stringRes)
            if (help.isNotEmpty()) {
              Text(
                text = "$provider: $help",
                style = SonanceStageTokens.type.caption,
                color = colors.inkSecondary,
              )
            }
          }
        }
      }
    AiDialog.PROVIDER ->
      StageSettingsChoiceDialog(
        title = stringResource(R.string.ai_provider),
        values = AI_PROVIDER_URLS.keys.toList(),
        current = aiProvider,
        valueText = { it },
        onSelect = onSelectProvider,
        onDismiss = onDismiss,
      )
    AiDialog.LANGUAGE ->
      StageSettingsChoiceDialog(
        title = stringResource(R.string.ai_target_language),
        values = LanguageCodeToName.keys.sortedBy { LanguageCodeToName[it] },
        current = translateLanguage,
        valueText = { LanguageCodeToName[it] ?: it },
        onSelect = onSelectLanguage,
        onDismiss = onDismiss,
      )
    AiDialog.OPENROUTER_KEY ->
      ApiKeyInputDialog(
        title = stringResource(R.string.ai_api_key),
        currentKey = openRouterApiKey,
        onSave = {
          onSaveOpenRouterKey(it)
          onDismiss()
        },
        onDismiss = onDismiss,
      )
    AiDialog.DEEPL_KEY ->
      ApiKeyInputDialog(
        title = "DeepL ${stringResource(R.string.ai_api_key)}",
        currentKey = deeplApiKey,
        onSave = {
          onSaveDeeplKey(it)
          onDismiss()
        },
        onDismiss = onDismiss,
      )
    AiDialog.BASE_URL ->
      if (aiProvider == "Custom") {
        TextFieldDialog(
          title = { Text(stringResource(R.string.ai_base_url)) },
          icon = { Icon(painterResource(R.drawable.link), null) },
          initialTextFieldValue = TextFieldValue(openRouterBaseUrl),
          onDone = { input -> if (onSaveBaseUrl(input)) onDismiss() },
          onDismiss = onDismiss,
        )
      }
    AiDialog.MODEL_PICKER ->
      StageSettingsChoiceDialog(
        title = stringResource(R.string.ai_model),
        values = commonModels + "custom_input",
        current = if (openRouterModel in commonModels) openRouterModel else "custom_input",
        valueText = { if (it == "custom_input") "Custom" else it },
        onSelect = { selection ->
          if (selection == "custom_input") onOpenCustomModel() else onSelectModel(selection)
        },
        onDismiss = onDismiss,
      )
    AiDialog.CUSTOM_MODEL ->
      TextFieldDialog(
        title = { Text(stringResource(R.string.ai_model)) },
        icon = { Icon(painterResource(R.drawable.discover_tune), null) },
        initialTextFieldValue = TextFieldValue(openRouterModel),
        onDone = { onSelectModel(it.trim()) },
        onDismiss = onDismiss,
      )
    null -> Unit
  }
}

@Composable
private fun ApiKeyInputDialog(
  title: String,
  currentKey: String,
  onSave: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  TextFieldDialog(
    title = { Text(title) },
    icon = { Icon(painterResource(R.drawable.key), null) },
    initialTextFieldValue = TextFieldValue(currentKey),
    isInputValid = { true },
    onReset =
      if (currentKey.isNotEmpty()) {
        {
          onSave("")
          LyricsTranslationHelper.cancelTranslation()
          LyricsTranslationHelper.resetStatus()
        }
      } else null,
    resetText = stringResource(R.string.remove),
    onDone = { raw ->
      val trimmed = raw.trim()
      if (trimmed.isEmpty()) {
        LyricsTranslationHelper.cancelTranslation()
        LyricsTranslationHelper.resetStatus()
      }
      onSave(trimmed)
    },
    onDismiss = onDismiss,
  )
}

private fun normalizeCustomAiUrl(rawUrl: String): String? {
  var url = rawUrl.trim()
  if (url.isBlank()) return ""
  if (!url.startsWith("http://") && !url.startsWith("https://")) {
    url = "https://$url"
  }
  if (!OpenRouterService.isUrlSafe(url)) return null
  if (!url.endsWith("/chat/completions") && !url.endsWith("/messages")) {
    url =
      when {
        url.endsWith("/v1") -> "$url/chat/completions"
        url.endsWith("/v1/") || url.endsWith("/") -> "${url}chat/completions"
        else -> "$url/chat/completions"
      }
  }
  return url
}

private suspend fun runAiConnectionTest(
  context: Context,
  provider: String,
  deeplApiKey: String,
  openRouterApiKey: String,
  openRouterBaseUrl: String,
  openRouterModel: String,
): Pair<Boolean, String> =
  try {
    if (provider == "DeepL") {
      if (deeplApiKey.isBlank()) {
        false to context.getString(R.string.ai_deepl_key_required)
      } else {
        val result = DeepLService.testConnection(deeplApiKey)
        val message =
          if (result.isSuccess) context.getString(R.string.ai_deepl_connected)
          else result.exceptionOrNull()?.message ?: context.getString(R.string.ai_deepl_failed)
        result.isSuccess to message
      }
    } else if (openRouterApiKey.isBlank() && provider != "Custom") {
      false to context.getString(R.string.ai_key_required, provider)
    } else {
      val targetUrl =
        if (provider == "Custom") openRouterBaseUrl.ifBlank { DEFAULT_OPENROUTER_URL }
        else
          AI_PROVIDER_URLS[provider]?.ifBlank { DEFAULT_OPENROUTER_URL } ?: DEFAULT_OPENROUTER_URL
      val result = OpenRouterService.testConnection(targetUrl, openRouterApiKey, openRouterModel)
      val message =
        if (result.isSuccess) context.getString(R.string.ai_connected, provider)
        else result.exceptionOrNull()?.message ?: context.getString(R.string.ai_connection_failed)
      result.isSuccess to message
    }
  } catch (e: Exception) {
    false to (e.localizedMessage ?: context.getString(R.string.ai_connection_error))
  }
