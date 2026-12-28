package vex.sonance.app.spotify

data class SpotifyCuratedPlaylist(
  val id: String,
  val title: String,
  val subtitle: String,
  val coverUrl: String,
  val isRanked: Boolean = false,
)

data class SpotifyCuratedShelf(
  val title: String,
  val playlists: List<SpotifyCuratedPlaylist>,
)

object SpotifyEditorial {
  const val TOP_50_INDONESIA_ID = "37i9dQZEVXbObFQZ3JLcXt"
  const val TOP_50_GLOBAL_ID = "37i9dQZEVXbMDoHDwVN2tF"

  val defaultShelves: List<SpotifyCuratedShelf> =
    listOf(
      SpotifyCuratedShelf(
        title = "Hits Populer",
        playlists =
          listOf(
            SpotifyCuratedPlaylist(
              id = "37i9dQZF1DXcBWIGoYBM5M",
              title = "Today's Top Hits",
              subtitle = "Lagu paling sering diputar sekarang",
              coverUrl = "https://i.scdn.co/image/ab67706f00000002ffe80c69d2e795ea01e63447",
            ),
            SpotifyCuratedPlaylist(
              id = "37i9dQZF1DXbYM3nMM0oPk",
              title = "Mega Hit Mix",
              subtitle = "Kumpulan lagu hits lintas waktu",
              coverUrl = "https://i.scdn.co/image/ab67706f00000002a3ea328f2589a7abf1ef46ca",
            ),
            SpotifyCuratedPlaylist(
              id = "37i9dQZF1DX9tPFwDMOaN1",
              title = "K-Pop ON! (온)",
              subtitle = "Rilisan dan lagu K-Pop terbaru",
              coverUrl = "https://i.scdn.co/image/ab67706f00000002d9e1c78d89a871a89873bb68",
            ),
            SpotifyCuratedPlaylist(
              id = "37i9dQZF1DX0BcQWzuB7ZO",
              title = "Dance Hits",
              subtitle = "Track dance dan elektronik pilihan",
              coverUrl = "https://i.scdn.co/image/ab67706f000000022382d0f8da7126b71670841a",
            ),
            SpotifyCuratedPlaylist(
              id = "37i9dQZF1DX0XUsuxWHRQd",
              title = "RapCaviar",
              subtitle = "Deretan hip-hop dan rap terkini",
              coverUrl = "https://i.scdn.co/image/ab67706f000000024a9c51e58f024feff1f2c35f",
            ),
          ),
      ),
      SpotifyCuratedShelf(
        title = "Fokus & Santai",
        playlists =
          listOf(
            SpotifyCuratedPlaylist(
              id = "37i9dQZF1DWWQRwui0ExPn",
              title = "lofi beats",
              subtitle = "Beat santai buat kerja atau belajar",
              coverUrl = "https://i.scdn.co/image/ab67706f00000002266beb50b0032b0f140a749e",
            ),
            SpotifyCuratedPlaylist(
              id = "37i9dQZF1DWZeKCadgRdKQ",
              title = "Deep Focus",
              subtitle = "Instrumental tenang untuk fokus",
              coverUrl = "https://i.scdn.co/image/ab67706f000000026020f2f6476db518ef747da4",
            ),
            SpotifyCuratedPlaylist(
              id = "37i9dQZF1DX4WYpdgoIcn6",
              title = "Chill Hits",
              subtitle = "Lagu santai buat istirahat",
              coverUrl = "https://i.scdn.co/image/ab67706f000000020408713c731caaf1f800615a",
            ),
            SpotifyCuratedPlaylist(
              id = "37i9dQZF1DX3rxVfibe1L0",
              title = "Mood Booster",
              subtitle = "Lagu ceria buat naikkan semangat",
              coverUrl = "https://i.scdn.co/image/ab67706f000000028191cc41d8585df6170b3e5e",
            ),
            SpotifyCuratedPlaylist(
              id = "37i9dQZF1DX4sWSpwq3LiO",
              title = "Peaceful Piano",
              subtitle = "Alunan piano pelan dan tenang",
              coverUrl = "https://i.scdn.co/image/ab67706f0000000270e1fb7db7b45809d6a80377",
            ),
            SpotifyCuratedPlaylist(
              id = "37i9dQZF1DXbTxeAdrVG2l",
              title = "All Out 90s",
              subtitle = "Lagu populer era 90-an",
              coverUrl = "https://i.scdn.co/image/ab67706f000000021eb48d2e1cd771ef1c6abc39",
            ),
            SpotifyCuratedPlaylist(
              id = "37i9dQZF1DX4o1oenSJRJd",
              title = "All Out 2000s",
              subtitle = "Hits ikonik dekade 2000-an",
              coverUrl = "https://i.scdn.co/image/ab67706f00000002043bfef44142136749fc2917",
            ),
          ),
      ),
    )

  private val CHART_TITLE_REGEX = Regex("""\b(?:top|viral)\s+\d+\b""", RegexOption.IGNORE_CASE)

  fun isRankedPlaylist(playlistId: String, title: String = ""): Boolean {
    val cleanId = playlistId.removePrefix("SPOTIFY_PLAYLIST_")
    if (cleanId.startsWith("37i9dQZEVXb")) return true
    if (defaultShelves.any { shelf -> shelf.playlists.any { it.id == cleanId && it.isRanked } }) {
      return true
    }
    return title.isNotBlank() && CHART_TITLE_REGEX.containsMatchIn(title)
  }
}
