package vex.sonance.app.ui.menu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import vex.sonance.app.R
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.ui.component.DefaultDialog
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.theme.SonanceStageTokens

private data class SongDnaInfo(
  val album: String,
  val meaning: String,
  val artistBio: String,
)

@Composable
internal fun SongDnaDialog(
  visible: Boolean,
  mediaMetadata: MediaMetadata,
  onDismiss: () -> Unit,
) {
  if (!visible) return

  val stage = SonanceStageTokens.colors
  var dnaAlbum by rememberSaveable { mutableStateOf("Fetching...") }
  var dnaMeaning by rememberSaveable { mutableStateOf("Fetching info from Wikipedia...") }
  var dnaBio by rememberSaveable { mutableStateOf("Fetching biography...") }
  var dnaFetched by rememberSaveable { mutableStateOf(false) }

  LaunchedEffect(mediaMetadata.id) {
    if (dnaFetched) return@LaunchedEffect
    val info = withContext(Dispatchers.IO) { fetchSongDna(mediaMetadata) }
    dnaAlbum = info.album
    dnaMeaning = info.meaning
    dnaBio = info.artistBio
    dnaFetched = true
  }

  DefaultDialog(
    onDismiss = onDismiss,
    icon = {
      Icon(
        painter = painterResource(R.drawable.ic_sonance_brain),
        contentDescription = null,
        tint = stage.accent,
        modifier = Modifier.size(24.dp),
      )
    },
    title = {
      Text(
        text = "Song DNA",
        fontWeight = FontWeight.Bold,
        style = SonanceStageTokens.type.sectionTitle,
        color = stage.inkPrimary,
      )
    },
    buttons = {
      StageActionButton(
        label = stringResource(android.R.string.ok),
        onClick = onDismiss,
      )
    },
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item {
        SongDnaSection(
          title = "Movie / Album",
          body = dnaAlbum,
          bodyColor = stage.inkPrimary,
        )
      }
      item { SongDnaSection(title = "About the Song", body = dnaMeaning) }
      item { SongDnaSection(title = "About the Artist", body = dnaBio) }
    }
  }
}

@Composable
private fun SongDnaSection(
  title: String,
  body: String,
  bodyColor: Color = SonanceStageTokens.colors.inkSecondary,
) {
  val stage = SonanceStageTokens.colors
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(
      text = title.uppercase(),
      style = SonanceStageTokens.type.microTag,
      fontWeight = FontWeight.Bold,
      color = stage.accent,
    )
    Text(
      text = body,
      style = SonanceStageTokens.type.body,
      color = bodyColor,
    )
  }
}

private fun fetchSongDna(mediaMetadata: MediaMetadata): SongDnaInfo {
  val artistName = mediaMetadata.artists.firstOrNull()?.name.orEmpty()
  val songTitle = mediaMetadata.title
  val fallbackAlbum = mediaMetadata.album?.title ?: "Unknown"

  return try {
    var album = fallbackAlbum
    var bio = "Biography not found."

    val songId = searchGeniusSongId("$artistName $songTitle")
    if (songId != -1) {
      val songObj =
        JSONObject(URL("https://genius.com/api/songs/$songId?text_format=plain").readText())
          .getJSONObject("response")
          .getJSONObject("song")

      if (songObj.has("album") && !songObj.isNull("album")) {
        album = songObj.getJSONObject("album").getString("name")
      }

      val artistId =
        if (songObj.has("primary_artist") && !songObj.isNull("primary_artist")) {
          songObj.getJSONObject("primary_artist").getInt("id")
        } else -1

      if (artistId != -1) {
        val artistObj =
          JSONObject(URL("https://genius.com/api/artists/$artistId?text_format=plain").readText())
            .getJSONObject("response")
            .getJSONObject("artist")
        if (artistObj.has("description") && !artistObj.isNull("description")) {
          val plain = artistObj.getJSONObject("description").getString("plain")
          if (plain != "?") bio = plain
        }
      }
    }

    val meaning = fetchWikipediaExtract("$songTitle $album") ?: "Info not found."
    if (bio == "Biography not found." && artistName.isNotBlank()) {
      fetchWikipediaExtract(artistName)?.let { bio = it }
    }

    SongDnaInfo(album = album, meaning = meaning, artistBio = bio)
  } catch (e: Exception) {
    e.printStackTrace()
    SongDnaInfo(
      album = fallbackAlbum,
      meaning = "Failed to fetch meaning.",
      artistBio = "Failed to fetch biography.",
    )
  }
}

private fun searchGeniusSongId(query: String): Int {
  val encoded = URLEncoder.encode(query, "UTF-8")
  val root = JSONObject(URL("https://genius.com/api/search/multi?q=$encoded").readText())
  val sections = root.getJSONObject("response").getJSONArray("sections")
  for (i in 0 until sections.length()) {
    val sec = sections.getJSONObject(i)
    val type = sec.getString("type")
    if (type == "top_hit" || type == "song") {
      val hits = sec.getJSONArray("hits")
      if (hits.length() > 0) {
        return hits.getJSONObject(0).getJSONObject("result").getInt("id")
      }
    }
  }
  return -1
}

private fun fetchWikipediaExtract(query: String): String? =
  try {
    val encodedQuery = URLEncoder.encode(query, "UTF-8")
    val searchUrl =
      URL(
        "https://en.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encodedQuery&utf8=&format=json"
      )
    val searchList = JSONObject(searchUrl.readText()).getJSONObject("query").getJSONArray("search")
    if (searchList.length() == 0) null
    else {
      val titleEnc = URLEncoder.encode(searchList.getJSONObject(0).getString("title"), "UTF-8")
      val extractUrl =
        URL(
          "https://en.wikipedia.org/w/api.php?action=query&prop=extracts&exsentences=4&exlimit=1&titles=$titleEnc&explaintext=1&format=json"
        )
      val pages = JSONObject(extractUrl.readText()).getJSONObject("query").getJSONObject("pages")
      val firstKey = pages.keys().next()
      pages.getJSONObject(firstKey).optString("extract", "").takeIf {
        it.isNotBlank() && !it.contains("may refer to")
      }
    }
  } catch (e: Exception) {
    e.printStackTrace()
    null
  }
