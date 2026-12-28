/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.system.changelog

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import vex.sonance.app.BuildConfig
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.R
import vex.sonance.app.ui.component.StageStatusStrip
import vex.sonance.app.ui.component.StageTopHeader
import vex.sonance.app.ui.component.parseMarkdown
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.utils.parseMarkdownToSections

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChangelogScreen(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
  versionTag: String = "v${BuildConfig.VERSION_NAME}",
) {
  val colors = SonanceStageTokens.colors
  val context = LocalContext.current
  var changelogSections by remember { mutableStateOf<List<ChangelogSection>>(emptyList()) }
  var updateImage by remember { mutableStateOf<String?>(null) }
  var updateDescription by remember { mutableStateOf<String?>(null) }
  var updateWarning by remember { mutableStateOf<String?>(null) }
  var isLoading by remember { mutableStateOf(true) }
  var hasError by remember { mutableStateOf(false) }
  var showingCached by remember { mutableStateOf(false) }
  val coroutineScope = rememberCoroutineScope()

  val bundledPatchMeta = remember { resolveBundledPatchMetadata(context, versionTag) }
  var patchTagName by remember { mutableStateOf(bundledPatchMeta?.tagName ?: PATCH_TAB_TAG) }
  var currentVersionTag by remember {
    mutableStateOf(bundledPatchMeta?.tagName ?: versionTag)
  }
  val initialCachedReleases = remember(context, versionTag) { listLocallyCachedReleases(context) }
  var availableReleases by remember {
    mutableStateOf(
      buildList {
        if (bundledPatchMeta != null) add(bundledPatchMeta)
        add(ReleaseMetadata(versionTag, versionTag, context.getString(R.string.current), null))
        initialCachedReleases.forEach { cached ->
          if (normalizeVersionTag(cached.tagName) != normalizeVersionTag(versionTag)) {
            add(cached)
          }
        }
      }.distinctBy { normalizeVersionTag(it.tagName) }
    )
  }
  var isFetchingOldReleases by remember { mutableStateOf(false) }

  val pullToRefreshState = rememberPullToRefreshState()
  val isRefreshing = isLoading || isFetchingOldReleases

  val scaleFraction = {
    if (isRefreshing) 1f
    else LinearOutSlowInEasing.transform(pullToRefreshState.distanceFraction).coerceIn(0f, 1f)
  }

  fun fetchChangelog(tag: String, forceRefresh: Boolean = false) {
    isLoading = true
    hasError = false
    coroutineScope.launch(Dispatchers.IO) {
      try {
        val cachedData = if (forceRefresh) null else loadChangelogFromCache(context, tag)
        if (cachedData != null) {
          withContext(Dispatchers.Main) {
            changelogSections = cachedData.sections
            updateImage = cachedData.image
            updateDescription = cachedData.description
            updateWarning = cachedData.warning
            isLoading = false
            showingCached = true
          }
        } else {
          val resolved =
            resolveRemoteOrAssetChangelog(
              context = context,
              tag = tag,
              isPatch = (tag == patchTagName),
              baseVersionTag = versionTag,
            )
          if (resolved != null) {
            saveChangelogToCache(
              context = context,
              versionTag = tag,
              sections = resolved.data.sections,
              image = resolved.data.image,
              description = resolved.data.description,
              warning = resolved.data.warning,
              releaseName = resolved.releaseName,
              releaseDate = resolved.releaseDate,
            )
            withContext(Dispatchers.Main) {
              changelogSections = resolved.data.sections
              updateImage = resolved.data.image
              updateDescription = resolved.data.description
              updateWarning = resolved.data.warning
              isLoading = false
              hasError = false
              showingCached = false
            }
          } else {
            Log.e("ChangelogScreen", "Unable to load changelog for $tag from remote or assets")
            withContext(Dispatchers.Main) {
              hasError = true
              isLoading = false
            }
          }
        }
      } catch (e: Exception) {
        Log.e("ChangelogScreen", "Error fetching changelog: ${e.message}")
        withContext(Dispatchers.Main) {
          hasError = true
          isLoading = false
        }
      }
    }
  }

  fun fetchOldReleases() {
    if (isFetchingOldReleases) return
    isFetchingOldReleases = true
    coroutineScope.launch(Dispatchers.IO) {
      try {
        val webManifest =
          fetchJsonFromUrl("https://sonance-web.vercel.app/latest.json", "application/json")
        val livePatchMeta =
          webManifest?.let { parsePatchMetadataFromManifest(it, versionTag) } ?: bundledPatchMeta

        val list = mutableListOf<ReleaseMetadata>()
        val releasesUrl = URL("https://api.github.com/repos/Vexxxz/Sonance/releases")
        val connection = releasesUrl.openConnection() as HttpURLConnection
        connection.connectTimeout = 5000
        connection.readTimeout = 5000
        connection.setRequestProperty("User-Agent", "Sonance-Changelog-App")
        connection.setRequestProperty("Accept", "application/vnd.github+json")

        if (connection.responseCode == 200) {
          val json = connection.inputStream.bufferedReader().use { it.readText() }
          val array = JSONArray(json)
          val outputFormatter = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.getDefault())

          for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val tagName = obj.getString("tag_name")
            if (!tagName.startsWith("v", ignoreCase = true)) continue

            val name = obj.optString("name", tagName)
            val publishedAt = obj.getString("published_at")
            val formattedDate =
              try {
                ZonedDateTime.parse(publishedAt).format(outputFormatter)
              } catch (e: Exception) {
                publishedAt
              }

            val assets = obj.optJSONArray("assets")
            var hasChangelogAsset = false
            if (assets != null) {
              for (j in 0 until assets.length()) {
                val asset = assets.getJSONObject(j)
                if (asset.optString("name") == "changelog.json") {
                  hasChangelogAsset = true
                  break
                }
              }
            }
            val hasMarkdownBody = obj.optString("body", "").isNotBlank()

            if (hasChangelogAsset || hasMarkdownBody) {
              list.add(ReleaseMetadata(tagName, name, formattedDate, null))
            }
          }
        } else {
          Log.e("ChangelogScreen", "GitHub API Error ${connection.responseCode}")
        }

        withContext(Dispatchers.Main) {
          val currentVersion =
            ReleaseMetadata(versionTag, versionTag, context.getString(R.string.current), null)
          val localCached = listLocallyCachedReleases(context)
          val merged = buildList {
            if (livePatchMeta != null) {
              patchTagName = livePatchMeta.tagName
              add(livePatchMeta)
            }
            add(currentVersion)
            addAll(list)
            addAll(localCached)
          }
          availableReleases = merged.distinctBy { normalizeVersionTag(it.tagName) }
          isFetchingOldReleases = false
        }
      } catch (e: Exception) {
        withContext(Dispatchers.Main) { isFetchingOldReleases = false }
      }
    }
  }

  LaunchedEffect(Unit) { fetchOldReleases() }

  LaunchedEffect(currentVersionTag) {
    fetchChangelog(currentVersionTag)
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(colors.canvas)
        .pullToRefresh(
          state = pullToRefreshState,
          isRefreshing = isRefreshing,
          onRefresh = { fetchChangelog(currentVersionTag, forceRefresh = true) },
        )
        .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Bottom))
        .windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal)),
  ) {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top)),
    ) {
      StageTopHeader(
        kicker = currentVersionTag,
        title = stringResource(R.string.changelog_title),
        onBack = { navController.navigateUp() },
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
      )

      if (availableReleases.isNotEmpty()) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            availableReleases.forEach { release ->
              val selected = currentVersionTag == release.tagName
              Box(
                modifier =
                  Modifier.clip(SonanceStageTokens.shapes.control)
                    .background(if (selected) colors.accent else colors.tray)
                    .border(
                      width = 1.dp,
                      color = if (selected) colors.accent else colors.border,
                      shape = SonanceStageTokens.shapes.control,
                    )
                    .clickable(role = Role.RadioButton) {
                      if (currentVersionTag != release.tagName) {
                        currentVersionTag = release.tagName
                      }
                    }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
              ) {
                Text(
                  text = release.tagName,
                  style = SonanceStageTokens.type.caption.copy(fontWeight = FontWeight.Bold),
                  color = if (selected) colors.onAccent else colors.inkPrimary,
                )
              }
            }
          }
          if (isFetchingOldReleases) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              strokeWidth = 2.dp,
              color = colors.accent,
            )
          }
        }
      }

      if (hasError && !isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
              Icons.Default.Error,
              contentDescription = null,
              tint = colors.error,
              modifier = Modifier.size(44.dp),
            )
            Spacer(Modifier.height(12.dp))
            Text(
              text = stringResource(R.string.error_loading_changelog),
              style = SonanceStageTokens.type.body,
              color = colors.error,
            )
          }
        }
      } else {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
          if (!(isLoading && availableReleases.isEmpty())) {
            Column(
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                val selectedMeta = availableReleases.firstOrNull { it.tagName == currentVersionTag }
                val headingText =
                  if (currentVersionTag == patchTagName) {
                    selectedMeta?.name?.takeIf { it.isNotBlank() } ?: currentVersionTag
                  } else {
                    currentVersionTag
                  }
                Text(
                  text = headingText,
                  style = SonanceStageTokens.type.stageDisplay,
                  color = colors.accent,
                  modifier = Modifier.weight(1f),
                )
                if (showingCached) {
                  Text(
                    text = stringResource(R.string.cached),
                    style = SonanceStageTokens.type.microTag,
                    color = colors.accent,
                    modifier =
                      Modifier.clip(SonanceStageTokens.shapes.tag)
                        .background(colors.accent.copy(alpha = 0.14f))
                        .border(1.dp, colors.accent.copy(alpha = 0.35f), SonanceStageTokens.shapes.tag)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                }
              }

              updateImage?.let { imageUrl ->
                AsyncImage(
                  model = imageUrl,
                  contentDescription = null,
                  modifier =
                    Modifier.fillMaxWidth()
                      .clip(SonanceStageTokens.shapes.sleeve)
                      .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.sleeve),
                  contentScale = ContentScale.FillWidth,
                )
              }

              updateDescription?.let { desc ->
                Text(
                  text = desc,
                  style = SonanceStageTokens.type.body,
                  color = colors.inkPrimary,
                )
              }

              if (changelogSections.isNotEmpty()) {
                changelogSections.forEach { section ->
                  val isHighlight = section.title.contains("highlight", ignoreCase = true)
                  Column(
                    modifier =
                      Modifier.fillMaxWidth()
                        .clip(SonanceStageTokens.shapes.row)
                        .background(if (isHighlight) colors.accent.copy(alpha = 0.08f) else colors.sleeve)
                        .border(
                          width = 1.dp,
                          color = if (isHighlight) colors.accent.copy(alpha = 0.45f) else colors.border,
                          shape = SonanceStageTokens.shapes.row,
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    if (section.title.isNotBlank()) {
                      Text(
                        text = section.title.uppercase(),
                        style = SonanceStageTokens.type.microTag.copy(fontWeight = FontWeight.Bold),
                        color = colors.accent,
                      )
                    }
                    section.items.forEach { item ->
                      val annotatedText = item.trim().parseMarkdown()
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                      ) {
                        Box(
                          modifier =
                            Modifier.padding(top = 8.dp)
                              .size(6.dp)
                              .background(colors.accent, CircleShape)
                        )
                        ClickableText(
                          text = annotatedText,
                          onClick = { offset ->
                            annotatedText
                              .getStringAnnotations("URL", offset, offset)
                              .firstOrNull()
                              ?.let {
                                ContextCompat.startActivity(
                                  context,
                                  Intent(Intent.ACTION_VIEW, Uri.parse(it.item)),
                                  null,
                                )
                              }
                          },
                          style = SonanceStageTokens.type.body.copy(color = colors.inkPrimary),
                        )
                      }
                    }
                  }
                }
              }

              updateWarning?.let { warning ->
                StageStatusStrip(
                  message = warning,
                  isError = true,
                )
              }

              Spacer(Modifier.height(24.dp))
            }
          }
        }
      }
    }

    Box(
      Modifier.align(Alignment.TopCenter).graphicsLayer {
        scaleX = scaleFraction()
        scaleY = scaleFraction()
      }
    ) {
      PullToRefreshDefaults.LoadingIndicator(
        state = pullToRefreshState,
        isRefreshing = isRefreshing,
      )
    }
  }
}

data class ChangelogSection(val title: String, val items: List<String>)

data class ReleaseMetadata(
  val tagName: String,
  val name: String,
  val date: String,
  val imageUrl: String?,
)

data class CachedChangelogData(
  val sections: List<ChangelogSection>,
  val image: String?,
  val description: String?,
  val warning: String?,
)

private data class ResolvedChangelog(
  val data: CachedChangelogData,
  val fromRemote: Boolean,
  val releaseName: String? = null,
  val releaseDate: String? = null,
)

private const val PATCH_TAB_TAG = "Update Kecil"

private fun normalizeVersionTag(tag: String): String =
  tag.removePrefix("v").removePrefix("V").removePrefix("b").trim()

private fun parsePatchMetadataFromManifest(
  manifest: JSONObject,
  expectedVersionTag: String,
): ReleaseMetadata? {
  val manifestVer = normalizeVersionTag(manifest.optString("tag_name", manifest.optString("version", "")))
  val expectedClean = normalizeVersionTag(expectedVersionTag)
  if (manifestVer.isNotEmpty() && manifestVer != expectedClean) return null
  val patchObj = manifest.optJSONObject("patch") ?: return null
  val parsed = parseChangelogJsonObject(patchObj)
  if (parsed.sections.isEmpty() && parsed.description.isNullOrBlank()) return null

  val patchTag = patchObj.optString("tag_name").takeIf { it.isNotBlank() } ?: PATCH_TAB_TAG
  val patchTitle = patchObj.optString("title").takeIf { it.isNotBlank() } ?: patchTag
  val publishedAt = patchObj.optString("published_at", "")
  val formattedDate =
    runCatching {
      ZonedDateTime.parse(publishedAt)
        .format(DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.getDefault()))
    }.getOrDefault(publishedAt)
  return ReleaseMetadata(patchTag, patchTitle, formattedDate, null)
}

private fun resolveBundledPatchMetadata(
  context: Context,
  expectedVersionTag: String,
): ReleaseMetadata? =
  runCatching {
    val raw = context.assets.open("changelog.json").bufferedReader().use { it.readText() }
    parsePatchMetadataFromManifest(JSONObject(raw), expectedVersionTag)
  }.getOrNull()

internal fun parseManifestChangelogForScreen(
  json: String,
  requestedTag: String,
  isPatch: Boolean,
  baseVersionTag: String,
): CachedChangelogData? {
  val obj = JSONObject(json)
  val manifestVer = normalizeVersionTag(obj.optString("tag_name", obj.optString("version", "")))
  val targetClean = normalizeVersionTag(if (isPatch) baseVersionTag else requestedTag)
  if (manifestVer.isNotEmpty() && manifestVer != targetClean) return null

  val sourceObj = if (isPatch) obj.optJSONObject("patch") ?: return null else obj
  val parsed = parseChangelogJsonObject(sourceObj)
  return parsed.takeIf { it.sections.isNotEmpty() || !it.description.isNullOrBlank() }
}

private fun formatPublishedDate(publishedAt: String): String {
  if (publishedAt.isBlank()) return ""
  return runCatching {
    ZonedDateTime.parse(publishedAt)
      .format(DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.getDefault()))
  }.getOrDefault(publishedAt)
}

fun archiveBundledChangelog(context: Context) {
  runCatching {
    val raw = context.assets.open("changelog.json").bufferedReader().use { it.readText() }
    val obj = JSONObject(raw)
    val rawTag =
      obj.optString("tag_name").takeIf { it.isNotBlank() }
        ?: obj.optString("version").takeIf { it.isNotBlank() }?.let { "v$it" }
        ?: "v${BuildConfig.VERSION_NAME}"
    val parsed = parseChangelogJsonObject(obj)
    if (parsed.sections.isEmpty() && parsed.description.isNullOrBlank()) return
    val releaseName = obj.optString("name", "").takeIf { it.isNotBlank() } ?: rawTag
    val releaseDate = formatPublishedDate(obj.optString("published_at", ""))
    saveChangelogToCache(
      context = context,
      versionTag = rawTag,
      sections = parsed.sections,
      image = parsed.image,
      description = parsed.description,
      warning = parsed.warning,
      releaseName = releaseName,
      releaseDate = releaseDate,
    )
  }
}

private fun parseChangelogJsonObject(changelogData: JSONObject): CachedChangelogData {
  val desc = changelogData.optString("description", null)?.takeIf { it.isNotBlank() }
  val imageUrl = changelogData.optString("image", null)?.takeIf { it.isNotBlank() }
  val warning = changelogData.optString("warning", null)?.takeIf { it.isNotBlank() }
  val changelogArray = changelogData.optJSONArray("changelog")

  val sections = mutableListOf<ChangelogSection>()
  if (changelogArray != null) {
    for (i in 0 until changelogArray.length()) {
      val sectionObj = changelogArray.optJSONObject(i)
      if (sectionObj != null) {
        val title = sectionObj.optString("title", "")
        val itemsArray = sectionObj.optJSONArray("items")
        val items = mutableListOf<String>()
        if (itemsArray != null) {
          for (j in 0 until itemsArray.length()) {
            items.add(itemsArray.getString(j))
          }
        }
        if (title.isNotBlank() || items.isNotEmpty()) {
          sections.add(ChangelogSection(title, items))
        }
      } else {
        val item = changelogArray.optString(i, "")
        if (item.isNotBlank()) {
          if (sections.isEmpty() || sections[0].title.isNotBlank()) {
            sections.add(0, ChangelogSection("", mutableListOf()))
          }
          @Suppress("UNCHECKED_CAST")
          (sections[0].items as MutableList<String>).add(item)
        }
      }
    }
  }

  return CachedChangelogData(
    sections = sections,
    image = imageUrl,
    description = desc,
    warning = warning,
  )
}

private fun fetchJsonFromUrl(url: String, acceptHeader: String): JSONObject? {
  return runCatching {
    val connection =
      (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 5000
        readTimeout = 5000
        setRequestProperty("User-Agent", "Sonance-Changelog-App")
        setRequestProperty("Accept", acceptHeader)
      }
    if (connection.responseCode == 200) {
      val body = connection.inputStream.bufferedReader().use { it.readText() }
      JSONObject(body)
    } else {
      Log.d("ChangelogScreen", "HTTP ${connection.responseCode} for $url")
      null
    }
  }.getOrNull()
}

private fun loadChangelogFromBundledAsset(
  context: Context,
  tag: String,
  isPatch: Boolean = false,
  baseVersionTag: String = tag,
): ResolvedChangelog? {
  return runCatching {
    val raw = context.assets.open("changelog.json").bufferedReader().use { it.readText() }
    val obj = JSONObject(raw)
    val parsed = parseManifestChangelogForScreen(raw, tag, isPatch, baseVersionTag) ?: return null
    ResolvedChangelog(
      data = parsed,
      fromRemote = false,
      releaseName = obj.optString("name", "").takeIf { it.isNotBlank() } ?: tag,
      releaseDate = formatPublishedDate(obj.optString("published_at", "")),
    )
  }.getOrNull()
}

private fun resolveRemoteOrAssetChangelog(
  context: Context,
  tag: String,
  isPatch: Boolean = false,
  baseVersionTag: String = tag,
): ResolvedChangelog? {
  fetchJsonFromUrl("https://sonance-web.vercel.app/latest.json", "application/json")?.let { obj ->
    val parsed =
      parseManifestChangelogForScreen(obj.toString(), tag, isPatch, baseVersionTag)
    if (parsed != null) {
      return ResolvedChangelog(parsed, fromRemote = true)
    }
  }

  if (isPatch) {
    loadChangelogFromBundledAsset(
      context = context,
      tag = tag,
      isPatch = true,
      baseVersionTag = baseVersionTag,
    )?.let { bundled ->
      return bundled
    }
    return null
  }

  fetchJsonFromUrl(
    "https://github.com/Vexxxz/Sonance/releases/download/$tag/changelog.json",
    "application/json",
  )?.let { obj ->
    val parsed = parseChangelogJsonObject(obj)
    if (parsed.sections.isNotEmpty() || !parsed.description.isNullOrBlank()) {
      return ResolvedChangelog(parsed, fromRemote = true)
    }
  }

  fetchJsonFromUrl(
    "https://api.github.com/repos/Vexxxz/Sonance/releases/tags/$tag",
    "application/vnd.github+json",
  )?.let { release ->
    var body = release.optString("body", "")
    val imageMatch = Regex("!\\[(.*?)\\]\\((.*?)\\)").find(body)
    val extractedImage = imageMatch?.groupValues?.getOrNull(2)?.takeIf { it.isNotBlank() }
    if (imageMatch != null) {
      body = body.replace(imageMatch.value, "").trim()
    }
    val (parsedDesc, parsedSections) = parseMarkdownToSections(body)
    val mappedSections = parsedSections.map { ChangelogSection(it.title, it.items) }
    val description = parsedDesc ?: body.takeIf { mappedSections.isEmpty() && it.isNotBlank() }
    if (mappedSections.isNotEmpty() || !description.isNullOrBlank()) {
      return ResolvedChangelog(
        CachedChangelogData(
          sections = mappedSections,
          image = extractedImage,
          description = description,
          warning = null,
        ),
        fromRemote = true,
      )
    }
  }

  loadChangelogFromBundledAsset(context, tag)?.let { bundled ->
    return bundled
  }

  return null
}

private fun cacheFileName(versionTag: String): String {
  val sanitized = versionTag.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "default" }
  return "changelog_cache_$sanitized.json"
}

private fun listLocallyCachedReleases(context: Context): List<ReleaseMetadata> {
  return runCatching {
    val files =
      context.filesDir.listFiles { file ->
        file.name.startsWith("changelog_cache_") && file.name.endsWith(".json")
      } ?: return emptyList()

    files
      .sortedByDescending { it.lastModified() }
      .mapNotNull { file ->
        runCatching {
          val obj = JSONObject(file.bufferedReader().use { it.readText() })
          val fallbackTag =
            file.name.removePrefix("changelog_cache_").removeSuffix(".json")
          val tagName = obj.optString("tagName").takeIf { it.isNotBlank() } ?: fallbackTag
          if (tagName == PATCH_TAB_TAG || tagName.contains("Update Kecil", ignoreCase = true)) {
            return@mapNotNull null
          }
          val name = obj.optString("releaseName").takeIf { it.isNotBlank() } ?: tagName
          val date = obj.optString("releaseDate").takeIf { it.isNotBlank() } ?: "Tersimpan"
          ReleaseMetadata(tagName, name, date, null)
        }.getOrNull()
      }
  }.getOrDefault(emptyList())
}

private fun saveChangelogToCache(
  context: Context,
  versionTag: String,
  sections: List<ChangelogSection>,
  image: String?,
  description: String?,
  warning: String?,
  releaseName: String? = null,
  releaseDate: String? = null,
) {
  try {
    val cacheData =
      JSONObject().apply {
        put("tagName", versionTag)
        if (!releaseName.isNullOrBlank()) put("releaseName", releaseName)
        if (!releaseDate.isNullOrBlank()) put("releaseDate", releaseDate)
        val sectionsArray = JSONArray()
        sections.forEach { section ->
          val sectionObj =
            JSONObject().apply {
              put("title", section.title)
              val itemsArray = JSONArray()
              section.items.forEach { itemsArray.put(it) }
              put("items", itemsArray)
            }
          sectionsArray.put(sectionObj)
        }
        put("sections", sectionsArray)
        put("image", image ?: "")
        put("description", description ?: "")
        put("warning", warning ?: "")
      }
    context.openFileOutput(cacheFileName(versionTag), Context.MODE_PRIVATE).use {
      it.write(cacheData.toString().toByteArray())
    }
  } catch (e: Exception) {
    Log.e("ChangelogCache", "Error saving cache", e)
  }
}

private fun loadChangelogFromCache(context: Context, versionTag: String): CachedChangelogData? {
  return try {
    val fileName = cacheFileName(versionTag)
    val cacheFile = File(context.filesDir, fileName)
    if (!cacheFile.exists()) return null
    val cacheData =
      JSONObject(
        context.openFileInput(fileName).use {
          it.bufferedReader().readText()
        }
      )

    val sectionsArray = cacheData.optJSONArray("sections")
    val sections = mutableListOf<ChangelogSection>()
    if (sectionsArray != null) {
      for (i in 0 until sectionsArray.length()) {
        val sectionObj = sectionsArray.getJSONObject(i)
        val title = sectionObj.getString("title")
        val itemsArray = sectionObj.getJSONArray("items")
        val items = mutableListOf<String>()
        for (j in 0 until itemsArray.length()) {
          items.add(itemsArray.getString(j))
        }
        sections.add(ChangelogSection(title, items))
      }
    }

    CachedChangelogData(
      sections = sections,
      image = cacheData.optString("image", null).takeIf { !it.isNullOrBlank() },
      description = cacheData.optString("description", null).takeIf { !it.isNullOrBlank() },
      warning = cacheData.optString("warning", null).takeIf { !it.isNullOrBlank() },
    )
  } catch (e: Exception) {
    null
  }
}
