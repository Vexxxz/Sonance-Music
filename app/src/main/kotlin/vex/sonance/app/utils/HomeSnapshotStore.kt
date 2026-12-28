package vex.sonance.app.utils

import android.content.Context
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import vex.sonance.innertube.models.Album
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.Artist
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.BrowseEndpoint
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.WatchEndpoint
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.pages.HomePage

/**
 * Persists the last filtered main [HomePage] (mood chips and sections) in app cache so cold/warm
 * launches render personalized Home shelves immediately while fresh network data loads in the
 * background.
 */
class HomeSnapshotStore(context: Context) {

  private val file = File(context.cacheDir, FILE_NAME)

  fun load(accountKey: String): HomePage? =
    try {
      if (!file.exists()) {
        null
      } else {
        val root = JSONObject(file.readText())
        if (root.optString("account") != accountKey) return null

        val chips =
          root.optJSONArray("chips")?.let { arr ->
            (0 until arr.length()).mapNotNull { readChip(arr.getJSONObject(it)) }
          }

        val sections = mutableListOf<HomePage.Section>()
        val sectionsArr = root.getJSONArray("sections")
        for (i in 0 until sectionsArr.length()) {
          val json = sectionsArr.getJSONObject(i)
          val items =
            json.getJSONArray("items").let { arr ->
              (0 until arr.length()).mapNotNull { readItem(arr.getJSONObject(it)) }
            }
          if (items.isNotEmpty()) {
            sections +=
              HomePage.Section(
                title = json.getString("title"),
                label = json.optStringOrNull("label"),
                thumbnail = json.optStringOrNull("thumbnail"),
                endpoint = json.optJSONObject("endpoint")?.let(::readBrowseEndpoint),
                items = items,
              )
          }
        }
        if (sections.isEmpty()) null else HomePage(chips = chips, sections = sections)
      }
    } catch (e: Exception) {
      Timber.tag(TAG).w(e, "Could not read Home snapshot")
      null
    }

  fun save(accountKey: String, page: HomePage) {
    try {
      val root = JSONObject().put("account", accountKey)
      page.chips?.let { chips ->
        root.put("chips", JSONArray().apply { chips.forEach { put(writeChip(it)) } })
      }
      val sectionsArr = JSONArray()
      page.sections.forEach { section ->
        val itemsArr = JSONArray().apply { section.items.mapNotNull(::writeItem).forEach(::put) }
        if (itemsArr.length() > 0) {
          sectionsArr.put(
            JSONObject()
              .put("title", section.title)
              .putOpt("label", section.label)
              .putOpt("thumbnail", section.thumbnail)
              .putOpt("endpoint", section.endpoint?.let(::writeBrowseEndpoint))
              .put("items", itemsArr)
          )
        }
      }
      root.put("sections", sectionsArr)

      val tmp = File(file.parentFile, "$FILE_NAME.tmp")
      tmp.writeText(root.toString())
      if (!tmp.renameTo(file)) {
        file.writeText(root.toString())
        tmp.delete()
      }
    } catch (e: Exception) {
      Timber.tag(TAG).w(e, "Could not save Home snapshot")
    }
  }

  private fun writeChip(chip: HomePage.Chip): JSONObject =
    JSONObject()
      .put("title", chip.title)
      .putOpt("endpoint", chip.endpoint?.let(::writeBrowseEndpoint))
      .putOpt("deselectEndpoint", chip.deselectEndPoint?.let(::writeBrowseEndpoint))

  private fun readChip(json: JSONObject): HomePage.Chip? {
    val title = json.optStringOrNull("title") ?: return null
    return HomePage.Chip(
      title = title,
      endpoint = json.optJSONObject("endpoint")?.let(::readBrowseEndpoint),
      deselectEndPoint = json.optJSONObject("deselectEndpoint")?.let(::readBrowseEndpoint),
    )
  }

  private fun writeBrowseEndpoint(endpoint: BrowseEndpoint): JSONObject =
    JSONObject().put("browseId", endpoint.browseId).putOpt("params", endpoint.params)

  private fun readBrowseEndpoint(json: JSONObject): BrowseEndpoint? {
    val browseId = json.optStringOrNull("browseId") ?: return null
    return BrowseEndpoint(browseId = browseId, params = json.optStringOrNull("params"))
  }

  private fun writeWatchEndpoint(endpoint: WatchEndpoint): JSONObject =
    JSONObject()
      .putOpt("videoId", endpoint.videoId)
      .putOpt("playlistId", endpoint.playlistId)
      .putOpt("params", endpoint.params)

  private fun readWatchEndpoint(json: JSONObject): WatchEndpoint =
    WatchEndpoint(
      videoId = json.optStringOrNull("videoId"),
      playlistId = json.optStringOrNull("playlistId"),
      params = json.optStringOrNull("params"),
    )

  private fun writeItem(item: YTItem): JSONObject? =
    when (item) {
      is SongItem ->
        JSONObject()
          .put("type", "song")
          .put("id", item.id)
          .put("title", item.title)
          .put("artists", JSONArray().apply { item.artists.forEach { put(writeArtist(it)) } })
          .putOpt("album", item.album?.let { JSONObject().put("name", it.name).put("id", it.id) })
          .putOpt("duration", item.duration)
          .putOpt("musicVideoType", item.musicVideoType)
          .put("thumbnail", item.thumbnail)
          .put("explicit", item.explicit)
          .putOpt("endpoint", item.endpoint?.let(::writeWatchEndpoint))
      is AlbumItem ->
        JSONObject()
          .put("type", "album")
          .put("browseId", item.browseId)
          .put("playlistId", item.playlistId)
          .put("id", item.id)
          .put("title", item.title)
          .putOpt(
            "artists",
            item.artists?.let { list ->
              JSONArray().apply { list.forEach { put(writeArtist(it)) } }
            },
          )
          .putOpt("year", item.year)
          .put("thumbnail", item.thumbnail)
          .put("explicit", item.explicit)
      is PlaylistItem ->
        JSONObject()
          .put("type", "playlist")
          .put("id", item.id)
          .put("title", item.title)
          .putOpt("author", item.author?.let(::writeArtist))
          .putOpt("songCountText", item.songCountText)
          .putOpt("thumbnail", item.thumbnail)
          .putOpt("playEndpoint", item.playEndpoint?.let(::writeWatchEndpoint))
          .putOpt("shuffleEndpoint", item.shuffleEndpoint?.let(::writeWatchEndpoint))
          .putOpt("radioEndpoint", item.radioEndpoint?.let(::writeWatchEndpoint))
          .put("isPodcast", item.isPodcast)
      is ArtistItem ->
        JSONObject()
          .put("type", "artist")
          .put("id", item.id)
          .put("title", item.title)
          .putOpt("thumbnail", item.thumbnail)
          .putOpt("channelId", item.channelId)
          .putOpt("playEndpoint", item.playEndpoint?.let(::writeWatchEndpoint))
          .putOpt("shuffleEndpoint", item.shuffleEndpoint?.let(::writeWatchEndpoint))
          .putOpt("radioEndpoint", item.radioEndpoint?.let(::writeWatchEndpoint))
    }

  private fun readItem(json: JSONObject): YTItem? =
    when (json.optString("type")) {
      "song" ->
        SongItem(
          id = json.getString("id"),
          title = json.getString("title"),
          artists =
            json.getJSONArray("artists").let { a ->
              (0 until a.length()).map { readArtist(a.getJSONObject(it)) }
            },
          album =
            json.optJSONObject("album")?.let {
              Album(name = it.getString("name"), id = it.getString("id"))
            },
          duration =
            if (json.has("duration") && !json.isNull("duration")) json.getInt("duration") else null,
          musicVideoType = json.optStringOrNull("musicVideoType"),
          thumbnail = json.getString("thumbnail"),
          explicit = json.optBoolean("explicit", false),
          endpoint = json.optJSONObject("endpoint")?.let(::readWatchEndpoint),
        )
      "album" ->
        AlbumItem(
          browseId = json.getString("browseId"),
          playlistId = json.getString("playlistId"),
          id = json.getString("id"),
          title = json.getString("title"),
          artists =
            json.optJSONArray("artists")?.let { a ->
              (0 until a.length()).map { readArtist(a.getJSONObject(it)) }
            },
          year = if (json.has("year") && !json.isNull("year")) json.getInt("year") else null,
          thumbnail = json.getString("thumbnail"),
          explicit = json.optBoolean("explicit", false),
        )
      "playlist" ->
        PlaylistItem(
          id = json.getString("id"),
          title = json.getString("title"),
          author = json.optJSONObject("author")?.let(::readArtist),
          songCountText = json.optStringOrNull("songCountText"),
          thumbnail = json.optStringOrNull("thumbnail"),
          playEndpoint = json.optJSONObject("playEndpoint")?.let(::readWatchEndpoint),
          shuffleEndpoint = json.optJSONObject("shuffleEndpoint")?.let(::readWatchEndpoint),
          radioEndpoint = json.optJSONObject("radioEndpoint")?.let(::readWatchEndpoint),
          isPodcast = json.optBoolean("isPodcast", false),
        )
      "artist" ->
        ArtistItem(
          id = json.getString("id"),
          title = json.getString("title"),
          thumbnail = json.optStringOrNull("thumbnail"),
          channelId = json.optStringOrNull("channelId"),
          playEndpoint = json.optJSONObject("playEndpoint")?.let(::readWatchEndpoint),
          shuffleEndpoint = json.optJSONObject("shuffleEndpoint")?.let(::readWatchEndpoint),
          radioEndpoint = json.optJSONObject("radioEndpoint")?.let(::readWatchEndpoint),
        )
      else -> null
    }

  private fun writeArtist(artist: Artist): JSONObject =
    JSONObject().put("name", artist.name).putOpt("id", artist.id)

  private fun readArtist(json: JSONObject): Artist =
    Artist(name = json.getString("name"), id = json.optStringOrNull("id"))

  private fun JSONObject.optStringOrNull(name: String): String? =
    if (has(name) && !isNull(name)) getString(name) else null

  private companion object {
    const val TAG = "HomeSnapshotStore"
    const val FILE_NAME = "home_feed_snapshot.json"
  }
}
