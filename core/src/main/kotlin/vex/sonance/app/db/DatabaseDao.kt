package vex.sonance.app.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.RewriteQueriesToDropUnusedColumns
import androidx.room.RoomWarnings
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import androidx.sqlite.db.SupportSQLiteQuery
import java.text.Collator
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Locale
import kotlin.random.Random
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import vex.sonance.app.constants.AlbumSortType
import vex.sonance.app.constants.ArtistSongSortType
import vex.sonance.app.constants.ArtistSortType
import vex.sonance.app.constants.PlaylistSortType
import vex.sonance.app.constants.SongSortType
import vex.sonance.app.db.entities.Album
import vex.sonance.app.db.entities.AlbumArtistMap
import vex.sonance.app.db.entities.AlbumEntity
import vex.sonance.app.db.entities.AlbumWithSongs
import vex.sonance.app.db.entities.Artist
import vex.sonance.app.db.entities.ArtistEntity
import vex.sonance.app.db.entities.BeatInfoEntity
import vex.sonance.app.db.entities.Event
import vex.sonance.app.db.entities.EventWithSong
import vex.sonance.app.db.entities.FormatEntity
import vex.sonance.app.db.entities.LyricsEntity
import vex.sonance.app.db.entities.PlayCountEntity
import vex.sonance.app.db.entities.Playlist
import vex.sonance.app.db.entities.PlaylistEntity
import vex.sonance.app.db.entities.PlaylistSong
import vex.sonance.app.db.entities.PlaylistSongMap
import vex.sonance.app.db.entities.RecognitionHistory
import vex.sonance.app.db.entities.RelatedSongMap
import vex.sonance.app.db.entities.SearchHistory
import vex.sonance.app.db.entities.SetVideoIdEntity
import vex.sonance.app.db.entities.Song
import vex.sonance.app.db.entities.SongAlbumMap
import vex.sonance.app.db.entities.SongArtistMap
import vex.sonance.app.db.entities.SongEntity
import vex.sonance.app.db.entities.SongWithStats
import vex.sonance.app.extensions.reversed
import vex.sonance.app.extensions.toSQLiteQuery
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.models.toSongEntity
import vex.sonance.app.ui.utils.resize
import vex.sonance.innertube.models.Artist as InnerTubeArtist
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.pages.AlbumPage
import vex.sonance.innertube.pages.ArtistPage

/** Primary Room DAO providing queries and transactional mutations for the music library. */
@Dao
interface DatabaseDao {
  @Transaction
  @Query("SELECT * FROM song WHERE inLibrary IS NOT NULL ORDER BY rowId")
  fun songsByRowIdAsc(): Flow<List<Song>>

  @Transaction
  @Query("SELECT * FROM song WHERE inLibrary IS NOT NULL ORDER BY inLibrary")
  fun songsByCreateDateAsc(): Flow<List<Song>>

  @Transaction
  @Query("SELECT * FROM song WHERE inLibrary IS NOT NULL ORDER BY title")
  fun songsByNameAsc(): Flow<List<Song>>

  @Transaction
  @Query("SELECT * FROM song WHERE inLibrary IS NOT NULL ORDER BY totalPlayTime")
  fun songsByPlayTimeAsc(): Flow<List<Song>>

  @Transaction
  @Query("SELECT * FROM song ORDER BY totalPlayTime DESC LIMIT :limit")
  fun topSongs(limit: Int): Flow<List<Song>>

  fun songs(
    sortType: SongSortType,
    descending: Boolean,
  ): Flow<List<Song>> =
    sortSongsFlow(
      sortType = sortType,
      descending = descending,
      byCreateDate = ::songsByCreateDateAsc,
      byName = ::songsByNameAsc,
      byArtist = { songsByRowIdAsc().map { it.sortedByArtistAndAlbum() } },
      byPlayTime = ::songsByPlayTimeAsc,
    )

  @Transaction
  @Query("SELECT * FROM song WHERE liked ORDER BY rowId")
  fun likedSongsByRowIdAsc(): Flow<List<Song>>

  @Transaction
  @Query("SELECT * FROM song WHERE liked ORDER BY likedDate")
  fun likedSongsByCreateDateAsc(): Flow<List<Song>>

  @Transaction
  @Query("SELECT * FROM song WHERE liked ORDER BY title")
  fun likedSongsByNameAsc(): Flow<List<Song>>

  @Transaction
  @Query("SELECT * FROM song WHERE liked ORDER BY totalPlayTime")
  fun likedSongsByPlayTimeAsc(): Flow<List<Song>>

  fun likedSongs(
    sortType: SongSortType,
    descending: Boolean,
  ): Flow<List<Song>> =
    sortSongsFlow(
      sortType = sortType,
      descending = descending,
      byCreateDate = ::likedSongsByCreateDateAsc,
      byName = ::likedSongsByNameAsc,
      byArtist = { likedSongsByRowIdAsc().map { it.sortedByArtistAndAlbum() } },
      byPlayTime = ::likedSongsByPlayTimeAsc,
    )

  @Transaction @Query("SELECT COUNT(1) FROM song WHERE liked") fun likedSongsCount(): Flow<Int>

  @Transaction
  @Query(
    "SELECT song.* FROM song JOIN song_album_map ON song.id = song_album_map.songId WHERE song_album_map.albumId = :albumId"
  )
  fun albumSongs(albumId: String): Flow<List<Song>>

  @Transaction
  @Query("SELECT * FROM playlist_song_map WHERE playlistId = :playlistId ORDER BY position")
  fun playlistSongs(playlistId: String): Flow<List<PlaylistSong>>

  @Transaction
  @Query(
    "SELECT song.* FROM song_artist_map JOIN song ON song_artist_map.songId = song.id WHERE artistId = :artistId AND inLibrary IS NOT NULL ORDER BY inLibrary"
  )
  fun artistSongsByCreateDateAsc(artistId: String): Flow<List<Song>>

  @Transaction
  @Query(
    "SELECT song.* FROM song_artist_map JOIN song ON song_artist_map.songId = song.id WHERE artistId = :artistId AND inLibrary IS NOT NULL ORDER BY title"
  )
  fun artistSongsByNameAsc(artistId: String): Flow<List<Song>>

  @Transaction
  @Query(
    "SELECT song.* FROM song_artist_map JOIN song ON song_artist_map.songId = song.id WHERE artistId = :artistId AND inLibrary IS NOT NULL ORDER BY totalPlayTime"
  )
  fun artistSongsByPlayTimeAsc(artistId: String): Flow<List<Song>>

  fun artistSongs(
    artistId: String,
    sortType: ArtistSongSortType,
    descending: Boolean,
    fromTimeStamp: Long? = null,
    toTimeStamp: Long? = null,
    limit: Int = -1,
  ): Flow<List<Song>> {
    val songsFlow =
      when (sortType) {
        ArtistSongSortType.CREATE_DATE -> artistSongsByCreateDateAsc(artistId)
        ArtistSongSortType.NAME -> artistSongsByNameAsc(artistId).map { it.sortedBySongTitle() }
        ArtistSongSortType.PLAY_TIME ->
          if (fromTimeStamp != null && toTimeStamp != null) {
            mostPlayedSongsByArtist(artistId, fromTimeStamp, toTimeStamp)
          } else {
            artistSongsByPlayTimeAsc(artistId)
          }
      }

    return songsFlow.map { songs ->
      val limitedSongs = if (limit > 0) songs.take(limit) else songs
      limitedSongs.reversed(descending)
    }
  }

  @Transaction
  @RewriteQueriesToDropUnusedColumns
  @Query(
    """
        SELECT s.*
        FROM song s
        JOIN (
            SELECT e.songId, SUM(e.playTime) as totalPlayTime
            FROM event e
            JOIN song_artist_map sam ON e.songId = sam.songId
            WHERE sam.artistId = :artistId AND e.timestamp >= :fromTimeStamp AND e.timestamp <= :toTimeStamp
            GROUP BY e.songId
        ) AS play_times ON s.id = play_times.songId
        ORDER BY play_times.totalPlayTime DESC
        """
  )
  fun mostPlayedSongsByArtist(
    artistId: String,
    fromTimeStamp: Long,
    toTimeStamp: Long,
  ): Flow<List<Song>>

  @Transaction
  @Query(
    "SELECT song.* FROM song_artist_map JOIN song ON song_artist_map.songId = song.id WHERE artistId = :artistId AND inLibrary IS NOT NULL LIMIT :previewSize"
  )
  fun artistSongsPreview(
    artistId: String,
    previewSize: Int = 3,
  ): Flow<List<Song>>

  // Room rereads relation queries after resetting the statement. Keep the randomized selection
  // deterministic for that statement, otherwise its relation map can lack IDs from the second pass.
  @Transaction
  @Query(
    """
        SELECT song.*
        FROM (SELECT *, COUNT(1) AS referredCount
              FROM related_song_map
              GROUP BY relatedSongId) map
                 JOIN song ON song.id = map.relatedSongId
        WHERE songId IN (SELECT songId
                         FROM (SELECT songId
                               FROM event
                               ORDER BY ROWID DESC
                               LIMIT 5)
                         UNION
                         SELECT songId
                         FROM (SELECT songId
                               FROM event
                               WHERE timestamp > :now - 86400000 * 7
                               GROUP BY songId
                               ORDER BY SUM(playTime) DESC
                               LIMIT 5)
                         UNION
                         SELECT id
                         FROM (SELECT id
                               FROM song
                               ORDER BY ((rowid * :randomSeed) & 2147483647), id
                               LIMIT 10))
          AND song.hideFromQuickPicks = 0
        ORDER BY ((song.rowid * :randomSeed) & 2147483647), song.id
        LIMIT 100
    """
  )
  fun quickPicks(
    now: Long = System.currentTimeMillis(),
    randomSeed: Int = Random.nextInt(1, Int.MAX_VALUE) or 1,
  ): Flow<List<Song>>

  @Query("SELECT id FROM song WHERE hideFromQuickPicks = 1")
  fun hiddenFromQuickPicksSongIds(): Flow<List<String>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query(
    """
        SELECT song.* FROM song
        JOIN event ON song.id = event.songId
        GROUP BY song.id
        ORDER BY MAX(event.timestamp) DESC, MAX(event.rowId) DESC
        LIMIT :limit
    """
  )
  fun recentlyPlayedSongs(limit: Int = 50): Flow<List<Song>>

  @Transaction
  @Query(
    """
        SELECT
            song.*
        FROM
            event
        JOIN
            song ON event.songId = song.id
        WHERE
            event.timestamp > (:now - 86400000 * 7 * 2)
        GROUP BY
            song.albumId
        HAVING
            song.albumId IS NOT NULL
        ORDER BY
            sum(event.playTime) DESC
        LIMIT :limit
        OFFSET :offset

        """
  )
  fun getRecommendationAlbum(
    now: Long = System.currentTimeMillis(),
    limit: Int = 5,
    offset: Int = 0,
  ): Flow<List<Song>>

  @Transaction
  @Query(
    """
        SELECT s.id, s.title, s.thumbnailUrl, s.isVideo,
               (SELECT name FROM artist WHERE id = sam.artistId) as artistName,
               (SELECT COUNT(1)
                FROM event
                WHERE songId = s.id
                  AND timestamp > :fromTimeStamp AND timestamp <= :toTimeStamp) AS songCountListened,
               (SELECT SUM(event.playTime)
                FROM event
                WHERE songId = s.id
                  AND timestamp > :fromTimeStamp AND timestamp <= :toTimeStamp) AS timeListened
        FROM song s
        LEFT JOIN song_artist_map sam ON s.id = sam.songId
        JOIN (SELECT songId
              FROM event
              WHERE timestamp > :fromTimeStamp
                AND timestamp <= :toTimeStamp
              GROUP BY songId
              ORDER BY SUM(playTime) DESC
              LIMIT :limit) AS top_songs ON s.id = top_songs.songId
        GROUP BY s.id
        ORDER BY timeListened DESC
        LIMIT :limit OFFSET :offset
        """
  )
  fun mostPlayedSongsStats(
    fromTimeStamp: Long,
    limit: Int = 6,
    offset: Int = 0,
    toTimeStamp: Long? = LocalDateTime.now().toInstant(ZoneOffset.UTC).toEpochMilli(),
  ): Flow<List<SongWithStats>>

  @Transaction
  @RewriteQueriesToDropUnusedColumns
  @Query(
    """
        SELECT song.*,
               (SELECT COUNT(1)
                FROM event
                WHERE songId = song.id
                  AND timestamp > :fromTimeStamp AND timestamp <= :toTimeStamp) AS songCountListened,
               (SELECT SUM(event.playTime)
                FROM event
                WHERE songId = song.id
                  AND timestamp > :fromTimeStamp AND timestamp <= :toTimeStamp) AS timeListened
        FROM song
        JOIN (SELECT event.songId AS songId, SUM(event.playTime) AS totalPlayTime
                     FROM event
                     JOIN song AS visible_song ON visible_song.id = event.songId
                     WHERE event.timestamp > :fromTimeStamp
                     AND event.timestamp <= :toTimeStamp
                     AND visible_song.hideFromQuickPicks = 0
                     AND (:hideVideoSongs = 0 OR visible_song.isVideo = 0)
                     GROUP BY songId
                     ORDER BY SUM(event.playTime) DESC
                     LIMIT :limit)
        ON song.id = songId
        ORDER BY totalPlayTime DESC
        LIMIT :limit
        OFFSET :offset
    """
  )
  fun mostPlayedSongs(
    fromTimeStamp: Long,
    limit: Int = 6,
    offset: Int = 0,
    toTimeStamp: Long? = LocalDateTime.now().toInstant(ZoneOffset.UTC).toEpochMilli(),
    hideVideoSongs: Boolean = false,
  ): Flow<List<Song>>

  @Transaction
  @RewriteQueriesToDropUnusedColumns
  @Query(
    """
        SELECT song.*,
               (SELECT COUNT(1)
                FROM event
                WHERE songId = song.id
                  AND timestamp > :fromTimeStamp AND timestamp <= :toTimeStamp) AS songCountListened,
               (SELECT SUM(event.playTime)
                FROM event
                WHERE songId = song.id
                  AND timestamp > :fromTimeStamp AND timestamp <= :toTimeStamp) AS timeListened
        FROM song
        JOIN (SELECT event.songId AS songId, SUM(event.playTime) AS totalPlayTime
                     FROM event
                     JOIN song AS visible_song ON visible_song.id = event.songId
                     WHERE event.timestamp > :fromTimeStamp
                     AND event.timestamp <= :toTimeStamp
                     AND visible_song.hideFromQuickPicks = 0
                     AND (:hideVideoSongs = 0 OR visible_song.isVideo = 0)
                     GROUP BY songId
                     ORDER BY SUM(event.playTime) ASC
                     LIMIT :limit)
        ON song.id = songId
        ORDER BY totalPlayTime ASC
        LIMIT :limit
        OFFSET :offset
    """
  )
  fun leastPlayedSongs(
    fromTimeStamp: Long,
    limit: Int = 6,
    offset: Int = 0,
    toTimeStamp: Long? = LocalDateTime.now().toInstant(ZoneOffset.UTC).toEpochMilli(),
    hideVideoSongs: Boolean = false,
  ): Flow<List<Song>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query(
    """
        SELECT artist.*,
               (SELECT COUNT(1)
                FROM song_artist_map
                         JOIN event ON song_artist_map.songId = event.songId
                WHERE artistId = artist.id
                  AND timestamp > :fromTimeStamp AND timestamp <= :toTimeStamp) AS songCount,
               (SELECT SUM(event.playTime)
                FROM song_artist_map
                         JOIN event ON song_artist_map.songId = event.songId
                WHERE artistId = artist.id
                  AND timestamp > :fromTimeStamp AND timestamp <= :toTimeStamp) AS timeListened
        FROM artist
                 JOIN(SELECT artistId, SUM(songTotalPlayTime) AS totalPlayTime
                      FROM song_artist_map
                               JOIN (SELECT songId, SUM(playTime) AS songTotalPlayTime
                                     FROM event
                                     WHERE timestamp > :fromTimeStamp
                                     AND timestamp <= :toTimeStamp
                                     GROUP BY songId) AS e
                                    ON song_artist_map.songId = e.songId
                      GROUP BY artistId
                      ORDER BY totalPlayTime DESC
                      LIMIT :limit
                      OFFSET :offset)
                     ON artist.id = artistId
    """
  )
  fun mostPlayedArtists(
    fromTimeStamp: Long,
    limit: Int = 6,
    offset: Int = 0,
    toTimeStamp: Long? = LocalDateTime.now().toInstant(ZoneOffset.UTC).toEpochMilli(),
  ): Flow<List<Artist>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query(
    """
    SELECT album.*,
           COUNT(DISTINCT song_album_map.songId) as downloadCount,
           (SELECT COUNT(1)
            FROM song_album_map
                     JOIN event e ON song_album_map.songId = e.songId
            WHERE albumId = album.id
              AND e.timestamp > :fromTimeStamp
              AND e.timestamp <= :toTimeStamp) AS songCountListened,
           (SELECT SUM(e.playTime)
            FROM song_album_map
                     JOIN event e ON song_album_map.songId = e.songId
            WHERE albumId = album.id
              AND e.timestamp > :fromTimeStamp
              AND e.timestamp <= :toTimeStamp) AS timeListened
    FROM album
    JOIN song_album_map ON album.id = song_album_map.albumId
    WHERE album.id IN (
        SELECT sam.albumId
        FROM event
                 JOIN song_album_map sam ON event.songId = sam.songId
        WHERE event.timestamp > :fromTimeStamp
          AND event.timestamp <= :toTimeStamp
        GROUP BY sam.albumId
        HAVING sam.albumId IS NOT NULL
    )
    GROUP BY album.id
    ORDER BY timeListened DESC
    LIMIT :limit OFFSET :offset
    """
  )
  fun mostPlayedAlbums(
    fromTimeStamp: Long,
    limit: Int = 6,
    offset: Int = 0,
    toTimeStamp: Long? = LocalDateTime.now().toInstant(ZoneOffset.UTC).toEpochMilli(),
  ): Flow<List<Album>>

  @Query(
    "SELECT SUM(playTime) FROM event WHERE timestamp >= :fromTimeStamp AND timestamp <= :toTimeStamp"
  )
  fun getTotalPlayTimeInRange(fromTimeStamp: Long, toTimeStamp: Long): Flow<Long?>

  @Query(
    "SELECT COUNT(DISTINCT songId) FROM event WHERE timestamp >= :fromTimeStamp AND timestamp <= :toTimeStamp"
  )
  fun getUniqueSongCountInRange(fromTimeStamp: Long, toTimeStamp: Long): Flow<Int>

  @Query(
    """
        SELECT COUNT(DISTINCT artistId)
        FROM event
        JOIN song_artist_map ON event.songId = song_artist_map.songId
        WHERE timestamp >= :fromTimeStamp AND timestamp <= :toTimeStamp
    """
  )
  fun getUniqueArtistCountInRange(fromTimeStamp: Long, toTimeStamp: Long): Flow<Int>

  @Query(
    """
        SELECT COUNT(DISTINCT albumId)
        FROM event
        JOIN song ON event.songId = song.id
        WHERE timestamp >= :fromTimeStamp AND timestamp <= :toTimeStamp
    """
  )
  fun getUniqueAlbumCountInRange(fromTimeStamp: Long, toTimeStamp: Long): Flow<Int>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query(
    """
        SELECT album.*, count(song.dateDownload) downloadCount
        FROM album_artist_map
            JOIN album ON album_artist_map.albumId = album.id
            JOIN song ON album_artist_map.albumId = song.albumId
        WHERE artistId = :artistId
        GROUP BY album.id
        LIMIT :previewSize
    """
  )
  fun artistAlbumsPreview(artistId: String, previewSize: Int = 6): Flow<List<Album>>

  @Query("SELECT sum(count) from playCount WHERE song = :songId")
  fun getLifetimePlayCount(songId: String?): Flow<Int>

  @Query("SELECT sum(count) from playCount WHERE song = :songId AND year = :year")
  fun getPlayCountByYear(songId: String?, year: Int): Flow<Int>

  @Query("SELECT count from playCount WHERE song = :songId AND year = :year AND month = :month")
  fun getPlayCountByMonth(songId: String?, year: Int, month: Int): Flow<Int>

  @Transaction
  @Query(
    """
        SELECT song.*
        FROM (SELECT n.songId      AS eid,
                     SUM(playTime) AS oldPlayTime,
                     newPlayTime
              FROM event
                       JOIN
                   (SELECT songId, SUM(playTime) AS newPlayTime
                    FROM event
                    WHERE timestamp > (:now - 86400000 * 30 * 1)
                    GROUP BY songId
                    ORDER BY newPlayTime) as n
                   ON event.songId = n.songId
              WHERE timestamp < (:now - 86400000 * 30 * 1)
              GROUP BY n.songId
              ORDER BY oldPlayTime) AS t
                 JOIN song on song.id = t.eid
        WHERE 0.2 * t.oldPlayTime > t.newPlayTime
          AND song.hideFromQuickPicks = 0
        ORDER BY ((song.rowid * :randomSeed) & 2147483647), song.id
        LIMIT 100
    """
  )
  fun forgottenFavorites(
    now: Long = System.currentTimeMillis(),
    randomSeed: Int = Random.nextInt(1, Int.MAX_VALUE) or 1,
  ): Flow<List<Song>>

  @Transaction
  @Query(
    """
        SELECT song.*
        FROM event
                 JOIN
             song ON event.songId = song.id
        WHERE event.timestamp > (:now - 86400000 * 7 * 2)
        GROUP BY song.albumId
        HAVING song.albumId IS NOT NULL
        ORDER BY sum(event.playTime) DESC
        LIMIT :limit
        OFFSET :offset
        """
  )
  fun recommendedAlbum(
    now: Long = System.currentTimeMillis(),
    limit: Int = 5,
    offset: Int = 0,
  ): Flow<List<Song>>

  @Transaction
  @Query("SELECT * FROM song WHERE id = :songId")
  fun song(songId: String?): Flow<Song?>

  @Transaction
  @Query("SELECT * FROM song WHERE id = :songId LIMIT 1")
  suspend fun getSongById(songId: String): Song?

  @Transaction
  @Query("SELECT * FROM song WHERE id = :songId LIMIT 1")
  fun getSongByIdBlocking(songId: String): Song?

  @Transaction
  @Query("SELECT * FROM song WHERE id IN (:songIds)")
  suspend fun getSongsByIds(songIds: List<String>): List<Song>

  @Transaction
  @Query("SELECT * FROM song WHERE id IN (:songIds)")
  fun getSongsByIdsFlow(songIds: List<String>): Flow<List<Song>>

  @Transaction
  @Query("SELECT * FROM song_artist_map WHERE songId = :songId")
  fun songArtistMap(songId: String): List<SongArtistMap>

  @Transaction @Query("SELECT * FROM song") fun allSongs(): Flow<List<Song>>

  @Transaction
  @Query(
    """
    SELECT * FROM song
    WHERE inLibrary IS NOT NULL OR liked
      OR EXISTS (SELECT 1 FROM playlist_song_map WHERE songId = song.id)
    ORDER BY rowId DESC
    """
  )
  fun carouselLibrarySongs(): Flow<List<Song>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query(
    """
        SELECT DISTINCT artist.*,
               (SELECT COUNT(1)
                FROM song_artist_map
                         JOIN event ON song_artist_map.songId = event.songId
                WHERE artistId = artist.id) AS songCount
        FROM artist
                 LEFT JOIN(SELECT artistId, SUM(songTotalPlayTime) AS totalPlayTime
                      FROM song_artist_map
                               JOIN (SELECT songId, SUM(playTime) AS songTotalPlayTime
                                     FROM event
                                     GROUP BY songId) AS e
                                    ON song_artist_map.songId = e.songId
                      GROUP BY artistId
                      ORDER BY totalPlayTime DESC) AS artistTotalPlayTime
                     ON artist.id = artistId
                     OR artist.bookmarkedAt IS NOT NULL
                     ORDER BY
                      CASE
                        WHEN artistTotalPlayTime.artistId IS NULL THEN 1
                        ELSE 0
                      END,
                      artistTotalPlayTime.totalPlayTime DESC
    """
  )
  fun allArtistsByPlayTime(): Flow<List<Artist>>

  @Query("SELECT * FROM set_video_id WHERE videoId = :videoId")
  suspend fun getSetVideoId(videoId: String): SetVideoIdEntity?

  @Transaction
  @Query("SELECT * FROM format WHERE id = :id")
  fun format(id: String?): Flow<FormatEntity?>

  @Transaction
  @Query("SELECT * FROM lyrics WHERE id = :id")
  fun lyrics(id: String?): Flow<LyricsEntity?>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query(
    "SELECT *, (SELECT COUNT(1) FROM song_artist_map JOIN song ON song_artist_map.songId = song.id WHERE artistId = artist.id AND song.inLibrary IS NOT NULL) AS songCount FROM artist WHERE songCount > 0 ORDER BY rowId"
  )
  fun artistsByCreateDateAsc(): Flow<List<Artist>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query(
    "SELECT *, (SELECT COUNT(1) FROM song_artist_map JOIN song ON song_artist_map.songId = song.id WHERE artistId = artist.id AND song.inLibrary IS NOT NULL) AS songCount FROM artist WHERE songCount > 0 ORDER BY name"
  )
  fun artistsByNameAsc(): Flow<List<Artist>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query(
    "SELECT *, (SELECT COUNT(1) FROM song_artist_map JOIN song ON song_artist_map.songId = song.id WHERE artistId = artist.id AND song.inLibrary IS NOT NULL) AS songCount FROM artist WHERE songCount > 0 ORDER BY songCount"
  )
  fun artistsBySongCountAsc(): Flow<List<Artist>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query(
    """
        SELECT artist.*,
               (SELECT COUNT(1)
                FROM song_artist_map
                         JOIN song ON song_artist_map.songId = song.id
                WHERE artistId = artist.id
                  AND song.inLibrary IS NOT NULL) AS songCount
        FROM artist
                 JOIN(SELECT artistId, SUM(totalPlayTime) AS totalPlayTime
                      FROM song_artist_map
                               JOIN song
                                    ON song_artist_map.songId = song.id
                      GROUP BY artistId
                      ORDER BY totalPlayTime)
                     ON artist.id = artistId
        WHERE songCount > 0
    """
  )
  fun artistsByPlayTimeAsc(): Flow<List<Artist>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query(
    "SELECT *, (SELECT COUNT(1) FROM song_artist_map JOIN song ON song_artist_map.songId = song.id WHERE artistId = artist.id AND song.inLibrary IS NOT NULL) AS songCount FROM artist WHERE bookmarkedAt IS NOT NULL ORDER BY bookmarkedAt"
  )
  fun artistsBookmarkedByCreateDateAsc(): Flow<List<Artist>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query(
    "SELECT *, (SELECT COUNT(1) FROM song_artist_map JOIN song ON song_artist_map.songId = song.id WHERE artistId = artist.id AND song.inLibrary IS NOT NULL) AS songCount FROM artist WHERE bookmarkedAt IS NOT NULL ORDER BY name"
  )
  fun artistsBookmarkedByNameAsc(): Flow<List<Artist>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query(
    "SELECT *, (SELECT COUNT(1) FROM song_artist_map JOIN song ON song_artist_map.songId = song.id WHERE artistId = artist.id AND song.inLibrary IS NOT NULL) AS songCount FROM artist WHERE bookmarkedAt IS NOT NULL ORDER BY songCount"
  )
  fun artistsBookmarkedBySongCountAsc(): Flow<List<Artist>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query(
    """
        SELECT artist.*,
               (SELECT COUNT(1)
                FROM song_artist_map
                         JOIN song ON song_artist_map.songId = song.id
                WHERE artistId = artist.id
                  AND song.inLibrary IS NOT NULL) AS songCount
        FROM artist
                 JOIN(SELECT artistId, SUM(totalPlayTime) AS totalPlayTime
                      FROM song_artist_map
                               JOIN song
                                    ON song_artist_map.songId = song.id
                      GROUP BY artistId
                      ORDER BY totalPlayTime)
                     ON artist.id = artistId
        WHERE bookmarkedAt IS NOT NULL
    """
  )
  fun artistsBookmarkedByPlayTimeAsc(): Flow<List<Artist>>

  fun artists(sortType: ArtistSortType, descending: Boolean): Flow<List<Artist>> =
    sortArtistsFlow(
      sortType = sortType,
      descending = descending,
      byCreateDate = ::artistsByCreateDateAsc,
      byName = ::artistsByNameAsc,
      bySongCount = ::artistsBySongCountAsc,
      byPlayTime = ::artistsByPlayTimeAsc,
    )

  fun artistsBookmarked(sortType: ArtistSortType, descending: Boolean): Flow<List<Artist>> =
    sortArtistsFlow(
      sortType = sortType,
      descending = descending,
      byCreateDate = ::artistsBookmarkedByCreateDateAsc,
      byName = ::artistsBookmarkedByNameAsc,
      bySongCount = ::artistsBookmarkedBySongCountAsc,
      byPlayTime = ::artistsBookmarkedByPlayTimeAsc,
    )

  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query(
    "SELECT *, (SELECT COUNT(1) FROM song_artist_map JOIN song ON song_artist_map.songId = song.id WHERE artistId = artist.id AND song.inLibrary IS NOT NULL) AS songCount FROM artist WHERE id = :id"
  )
  fun artist(id: String): Flow<Artist?>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query(
    "SELECT * FROM album WHERE EXISTS(SELECT * FROM song WHERE song.albumId = album.id AND song.inLibrary IS NOT NULL) ORDER BY rowId"
  )
  fun albumsByCreateDateAsc(): Flow<List<Album>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query(
    "SELECT * FROM album WHERE EXISTS(SELECT * FROM song WHERE song.albumId = album.id AND song.inLibrary IS NOT NULL) ORDER BY title"
  )
  fun albumsByNameAsc(): Flow<List<Album>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query(
    "SELECT * FROM album WHERE EXISTS(SELECT * FROM song WHERE song.albumId = album.id AND song.inLibrary IS NOT NULL) ORDER BY year"
  )
  fun albumsByYearAsc(): Flow<List<Album>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query(
    "SELECT * FROM album WHERE EXISTS(SELECT * FROM song WHERE song.albumId = album.id AND song.inLibrary IS NOT NULL) ORDER BY songCount"
  )
  fun albumsBySongCountAsc(): Flow<List<Album>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query(
    "SELECT * FROM album WHERE EXISTS(SELECT * FROM song WHERE song.albumId = album.id AND song.inLibrary IS NOT NULL) ORDER BY duration"
  )
  fun albumsByLengthAsc(): Flow<List<Album>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query(
    """
        SELECT album.*
        FROM album
                 JOIN song
                      ON song.albumId = album.id
        WHERE EXISTS(SELECT * FROM song WHERE song.albumId = album.id AND song.inLibrary IS NOT NULL)
        GROUP BY album.id
        ORDER BY SUM(song.totalPlayTime)
    """
  )
  fun albumsByPlayTimeAsc(): Flow<List<Album>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query("SELECT * FROM album WHERE bookmarkedAt IS NOT NULL ORDER BY rowId")
  fun albumsLikedByCreateDateAsc(): Flow<List<Album>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query("SELECT * FROM album WHERE bookmarkedAt IS NOT NULL ORDER BY title")
  fun albumsLikedByNameAsc(): Flow<List<Album>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query("SELECT * FROM album WHERE bookmarkedAt IS NOT NULL ORDER BY year")
  fun albumsLikedByYearAsc(): Flow<List<Album>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query("SELECT * FROM album WHERE bookmarkedAt IS NOT NULL ORDER BY songCount")
  fun albumsLikedBySongCountAsc(): Flow<List<Album>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query("SELECT * FROM album WHERE bookmarkedAt IS NOT NULL ORDER BY duration")
  fun albumsLikedByLengthAsc(): Flow<List<Album>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query(
    """
        SELECT album.*
        FROM album
                 JOIN song
                      ON song.albumId = album.id
        WHERE bookmarkedAt IS NOT NULL
        GROUP BY album.id
        ORDER BY SUM(song.totalPlayTime)
    """
  )
  fun albumsLikedByPlayTimeAsc(): Flow<List<Album>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query("SELECT * FROM album WHERE isUploaded = 1 ORDER BY rowId")
  fun albumsUploadedByCreateDateAsc(): Flow<List<Album>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query("SELECT * FROM album WHERE bookmarkedAt IS NOT NULL ORDER BY title")
  fun albumsUploadedByNameAsc(): Flow<List<Album>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query("SELECT * FROM album WHERE bookmarkedAt IS NOT NULL ORDER BY year")
  fun albumsUploadedByYearAsc(): Flow<List<Album>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query("SELECT * FROM album WHERE bookmarkedAt IS NOT NULL ORDER BY songCount")
  fun albumsUploadedBySongCountAsc(): Flow<List<Album>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query("SELECT * FROM album WHERE bookmarkedAt IS NOT NULL ORDER BY duration")
  fun albumsUploadedByLengthAsc(): Flow<List<Album>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query(
    """
        SELECT album.*
        FROM album
                 JOIN song
                      ON song.albumId = album.id
        WHERE bookmarkedAt IS NOT NULL
        GROUP BY album.id
        ORDER BY SUM(song.totalPlayTime)
    """
  )
  fun albumsUploadedByPlayTimeAsc(): Flow<List<Album>>

  fun albums(
    sortType: AlbumSortType,
    descending: Boolean,
  ): Flow<List<Album>> =
    sortAlbumsFlow(
      sortType = sortType,
      descending = descending,
      byCreateDate = ::albumsByCreateDateAsc,
      byName = ::albumsByNameAsc,
      byYear = ::albumsByYearAsc,
      bySongCount = ::albumsBySongCountAsc,
      byLength = ::albumsByLengthAsc,
      byPlayTime = ::albumsByPlayTimeAsc,
    )

  fun albumsLiked(
    sortType: AlbumSortType,
    descending: Boolean,
  ): Flow<List<Album>> =
    sortAlbumsFlow(
      sortType = sortType,
      descending = descending,
      byCreateDate = ::albumsLikedByCreateDateAsc,
      byName = ::albumsLikedByNameAsc,
      byYear = ::albumsLikedByYearAsc,
      bySongCount = ::albumsLikedBySongCountAsc,
      byLength = ::albumsLikedByLengthAsc,
      byPlayTime = ::albumsLikedByPlayTimeAsc,
    )

  fun albumsUploaded(
    sortType: AlbumSortType,
    descending: Boolean,
  ): Flow<List<Album>> =
    sortAlbumsFlow(
      sortType = sortType,
      descending = descending,
      byCreateDate = ::albumsUploadedByCreateDateAsc,
      byName = ::albumsUploadedByNameAsc,
      byYear = ::albumsUploadedByYearAsc,
      bySongCount = ::albumsUploadedBySongCountAsc,
      byLength = ::albumsUploadedByLengthAsc,
      byPlayTime = ::albumsUploadedByPlayTimeAsc,
    )

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query("SELECT * FROM album WHERE id = :id")
  fun album(id: String): Flow<Album?>

  @Transaction
  @Query("SELECT * FROM album WHERE id = :albumId")
  fun albumWithSongs(albumId: String): Flow<AlbumWithSongs?>

  @Transaction
  @Query("SELECT * FROM album_artist_map WHERE albumId = :albumId")
  fun albumArtistMaps(albumId: String): List<AlbumArtistMap>

  @Transaction
  @Query(
    "SELECT *, (SELECT COUNT(*) FROM playlist_song_map WHERE playlistId = playlist.id) AS songCount FROM playlist WHERE bookmarkedAt IS NOT NULL ORDER BY rowId"
  )
  fun playlistsByCreateDateAsc(): Flow<List<Playlist>>

  @Transaction
  @Query(
    "SELECT *, (SELECT COUNT(*) FROM playlist_song_map WHERE playlistId = playlist.id) AS songCount FROM playlist WHERE bookmarkedAt IS NOT NULL ORDER BY lastUpdateTime"
  )
  fun playlistsByUpdatedDateAsc(): Flow<List<Playlist>>

  @Transaction
  @Query(
    "SELECT *, (SELECT COUNT(*) FROM playlist_song_map WHERE playlistId = playlist.id) AS songCount FROM playlist WHERE bookmarkedAt IS NOT NULL ORDER BY name"
  )
  fun playlistsByNameAsc(): Flow<List<Playlist>>

  @Transaction
  @Query(
    "SELECT *, (SELECT COUNT(*) FROM playlist_song_map WHERE playlistId = playlist.id) AS songCount FROM playlist WHERE isEditable AND bookmarkedAt IS NOT NULL ORDER BY name"
  )
  fun editablePlaylistsByNameAsc(): Flow<List<Playlist>>

  @Transaction
  @Query(
    "SELECT *, (SELECT COUNT(*) FROM playlist_song_map WHERE playlistId = playlist.id) AS songCount FROM playlist WHERE bookmarkedAt IS NOT NULL ORDER BY songCount"
  )
  fun playlistsBySongCountAsc(): Flow<List<Playlist>>

  fun playlists(
    sortType: PlaylistSortType,
    descending: Boolean,
  ): Flow<List<Playlist>> =
    when (sortType) {
      PlaylistSortType.CREATE_DATE -> playlistsByCreateDateAsc()
      PlaylistSortType.NAME ->
        playlistsByNameAsc().map { playlists ->
          val collator = primaryCollator()
          playlists.sortedWith(compareBy(collator) { it.playlist.name })
        }
      PlaylistSortType.SONG_COUNT -> playlistsBySongCountAsc()
      PlaylistSortType.LAST_UPDATED -> playlistsByUpdatedDateAsc()
    }.map { list ->
      val (pinned, unpinned) = list.reversed(descending).partition { it.playlist.isPinned }
      pinned + unpinned
    }

  @Transaction
  @Query(
    "SELECT *, (SELECT COUNT(*) FROM playlist_song_map WHERE playlistId = playlist.id) AS songCount FROM playlist WHERE id = :playlistId"
  )
  fun playlist(playlistId: String): Flow<Playlist?>

  @Transaction
  @Query(
    "SELECT *, (SELECT COUNT(*) FROM playlist_song_map WHERE playlistId = playlist.id) AS songCount FROM playlist WHERE id = :playlistId"
  )
  suspend fun getPlaylistById(playlistId: String): Playlist?

  @Transaction
  @Query(
    "SELECT *, (SELECT COUNT(*) FROM playlist_song_map WHERE playlistId = playlist.id) AS songCount FROM playlist WHERE id = :playlistId"
  )
  fun getPlaylistByIdBlocking(playlistId: String): Playlist?

  @Transaction
  @Query(
    "SELECT *, (SELECT COUNT(*) FROM playlist_song_map WHERE playlistId = playlist.id) AS songCount FROM playlist WHERE isEditable AND bookmarkedAt IS NOT NULL ORDER BY rowId"
  )
  fun editablePlaylistsByCreateDateAsc(): Flow<List<Playlist>>

  @Transaction
  @Query(
    "SELECT *, (SELECT COUNT(*) FROM playlist_song_map WHERE playlistId = playlist.id) AS songCount FROM playlist WHERE browseId = :browseId"
  )
  fun playlistByBrowseId(browseId: String): Flow<Playlist?>

  @Transaction
  @Query(
    "SELECT COUNT(*) from playlist_song_map WHERE playlistId = :playlistId AND songId = :songId LIMIT 1"
  )
  fun checkInPlaylist(
    playlistId: String,
    songId: String,
  ): Int

  @Query(
    "SELECT songId from playlist_song_map WHERE playlistId = :playlistId AND songId IN (:songIds)"
  )
  fun playlistDuplicates(
    playlistId: String,
    songIds: List<String>,
  ): List<String>

  @Transaction
  fun addSongToPlaylist(playlist: Playlist, songIds: List<String>) {
    var position = playlist.songCount
    songIds.forEach { id ->
      insert(PlaylistSongMap(songId = id, playlistId = playlist.id, position = position++))
    }
  }

  fun downloadedSongs(sortType: SongSortType, descending: Boolean): Flow<List<Song>> =
    sortSongsFlow(
      sortType = sortType,
      descending = descending,
      byCreateDate = ::downloadedSongsByCreateDateAsc,
      byName = ::downloadedSongsByNameAsc,
      byArtist = { downloadedSongsByNameAsc().map { it.sortedByArtistName() } },
      byPlayTime = ::downloadedSongsByPlayTimeAsc,
    )

  @Transaction
  @Query("SELECT * FROM song WHERE isDownloaded = 1 ORDER BY dateDownload ASC, rowId ASC")
  fun downloadedSongsByCreateDateAsc(): Flow<List<Song>>

  @Transaction
  @Query("SELECT * FROM song WHERE isDownloaded = 1 ORDER BY title")
  fun downloadedSongsByNameAsc(): Flow<List<Song>>

  @Transaction
  @Query("SELECT * FROM song WHERE isDownloaded = 1 ORDER BY totalPlayTime")
  fun downloadedSongsByPlayTimeAsc(): Flow<List<Song>>

  @Query("UPDATE song SET isDownloaded = :downloaded, dateDownload = :date WHERE id = :songId")
  fun updateDownloadedInfo(songId: String, downloaded: Boolean, date: LocalDateTime?)

  @Transaction
  @Query("SELECT * FROM song WHERE isUploaded = 1 ORDER BY dateDownload")
  fun uploadedSongsByCreateDateAsc(): Flow<List<Song>>

  @Transaction
  @Query("SELECT * FROM song WHERE isUploaded = 1 ORDER BY title")
  fun uploadedSongsByNameAsc(): Flow<List<Song>>

  @Transaction
  @Query("SELECT * FROM song WHERE isUploaded = 1 ORDER BY totalPlayTime")
  fun uploadedSongsByPlayTimeAsc(): Flow<List<Song>>

  @Transaction
  @Query("SELECT * FROM song WHERE isUploaded = 1 ORDER BY rowId")
  fun uploadedSongsByRowIdAsc(): Flow<List<Song>>

  fun uploadedSongs(
    sortType: SongSortType,
    descending: Boolean,
  ): Flow<List<Song>> =
    sortSongsFlow(
      sortType = sortType,
      descending = descending,
      byCreateDate = ::uploadedSongsByCreateDateAsc,
      byName = ::uploadedSongsByNameAsc,
      byArtist = { uploadedSongsByRowIdAsc().map { it.sortedByArtistAndAlbum() } },
      byPlayTime = ::uploadedSongsByPlayTimeAsc,
    )

  @Transaction
  @Query(
    "SELECT * FROM song WHERE title LIKE '%' || :query || '%' AND inLibrary IS NOT NULL LIMIT :previewSize"
  )
  fun searchSongs(
    query: String,
    previewSize: Int = Int.MAX_VALUE,
  ): Flow<List<Song>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query(
    "SELECT *, (SELECT COUNT(1) FROM song_artist_map JOIN song ON song_artist_map.songId = song.id WHERE artistId = artist.id AND song.inLibrary IS NOT NULL) AS songCount FROM artist WHERE name LIKE '%' || :query || '%' AND songCount > 0 LIMIT :previewSize"
  )
  fun searchArtists(
    query: String,
    previewSize: Int = Int.MAX_VALUE,
  ): Flow<List<Artist>>

  @Transaction
  @SuppressWarnings(RoomWarnings.QUERY_MISMATCH)
  @Query(
    "SELECT * FROM album WHERE title LIKE '%' || :query || '%' AND EXISTS(SELECT * FROM song WHERE song.albumId = album.id AND song.inLibrary IS NOT NULL) LIMIT :previewSize"
  )
  fun searchAlbums(
    query: String,
    previewSize: Int = Int.MAX_VALUE,
  ): Flow<List<Album>>

  @Transaction
  @Query(
    "SELECT *, (SELECT COUNT(*) FROM playlist_song_map WHERE playlistId = playlist.id) AS songCount FROM playlist WHERE name LIKE '%' || :query || '%' LIMIT :previewSize"
  )
  fun searchPlaylists(
    query: String,
    previewSize: Int = Int.MAX_VALUE,
  ): Flow<List<Playlist>>

  @Transaction
  @Query("SELECT * FROM event ORDER BY rowId DESC")
  fun events(): Flow<List<EventWithSong>>

  @Transaction
  @Query("SELECT * FROM event WHERE timestamp >= :fromTimeStamp AND timestamp < :toTimeStamp")
  fun eventsForPeriod(
    fromTimeStamp: Long,
    toTimeStamp: Long,
  ): Flow<List<EventWithSong>>

  @Transaction
  @Query("SELECT * FROM event ORDER BY rowId ASC LIMIT 1")
  fun firstEvent(): Flow<EventWithSong?>

  @Query("SELECT COUNT(*) FROM event") fun eventCount(): Flow<Int>

  @Transaction @Query("DELETE FROM event") fun clearListenHistory()

  @Transaction
  @Query("SELECT * FROM search_history WHERE `query` LIKE :query || '%' ORDER BY id DESC")
  fun searchHistory(query: String = ""): Flow<List<SearchHistory>>

  @Transaction @Query("DELETE FROM search_history") fun clearSearchHistory()

  @Transaction
  @Query("SELECT * FROM recognition_history ORDER BY recognizedAt DESC")
  fun recognitionHistory(): Flow<List<RecognitionHistory>>

  @Transaction
  @Query("SELECT * FROM recognition_history WHERE id = :id")
  fun recognitionHistoryById(id: Long): Flow<RecognitionHistory?>

  @Transaction
  @Query(
    "SELECT * FROM recognition_history WHERE title LIKE '%' || :query || '%' OR artist LIKE '%' || :query || '%' ORDER BY recognizedAt DESC"
  )
  fun searchRecognitionHistory(query: String): Flow<List<RecognitionHistory>>

  @Transaction @Query("DELETE FROM recognition_history") fun clearRecognitionHistory()

  @Transaction
  @Query("DELETE FROM recognition_history WHERE id = :id")
  fun deleteRecognitionHistoryById(id: Long)

  @Transaction
  @Query("UPDATE recognition_history SET liked = :liked WHERE id = :id")
  fun updateRecognitionHistoryLiked(id: Long, liked: Boolean)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  fun insert(recognitionHistory: RecognitionHistory): Long

  @Delete fun delete(recognitionHistory: RecognitionHistory)

  @Query("UPDATE song SET totalPlayTime = totalPlayTime + :playTime WHERE id = :songId")
  fun incrementTotalPlayTime(songId: String, playTime: Long)

  @Query("UPDATE song SET liked = :liked, likedDate = :likedDate WHERE id = :songId")
  fun updateLikedStatus(songId: String, liked: Boolean, likedDate: LocalDateTime?)

  @Query(
    "UPDATE playCount SET count = count + 1 WHERE song = :songId AND year = :year AND month = :month"
  )
  fun incrementPlayCount(songId: String, year: Int, month: Int)

  @Transaction
  fun incrementPlayCount(songId: String) {
    val time = LocalDateTime.now().atOffset(ZoneOffset.UTC)
    insert(PlayCountEntity(songId, time.year, time.monthValue, 0))
    incrementPlayCount(songId, time.year, time.monthValue)
  }

  @Transaction
  @Query("UPDATE song SET inLibrary = :inLibrary WHERE id = :songId")
  fun inLibrary(
    songId: String,
    inLibrary: LocalDateTime?,
  )

  @Transaction
  @Query(
    "UPDATE song SET libraryAddToken = :libraryAddToken, libraryRemoveToken = :libraryRemoveToken WHERE id = :songId"
  )
  fun addLibraryTokens(
    songId: String,
    libraryAddToken: String?,
    libraryRemoveToken: String?,
  )

  @Transaction
  @Query("SELECT COUNT(1) FROM related_song_map WHERE songId = :songId LIMIT 1")
  fun hasRelatedSongs(songId: String): Boolean

  @Transaction
  @Query(
    "SELECT song.* FROM (SELECT * from related_song_map GROUP BY relatedSongId) map JOIN song ON song.id = map.relatedSongId where songId = :songId"
  )
  fun getRelatedSongs(songId: String): Flow<List<Song>>

  @Transaction
  @Query(
    """
        SELECT song.*
        FROM (SELECT *
              FROM related_song_map
              GROUP BY relatedSongId) map
                 JOIN
             song
             ON song.id = map.relatedSongId
        WHERE songId = :songId
        """
  )
  fun relatedSongs(songId: String): List<Song>

  @Transaction
  @Query(
    """
        UPDATE playlist_song_map SET position =
            CASE
                WHEN position < :fromPosition THEN position + 1
                WHEN position > :fromPosition THEN position - 1
                ELSE :toPosition
            END
        WHERE playlistId = :playlistId AND position BETWEEN MIN(:fromPosition, :toPosition) AND MAX(:fromPosition, :toPosition)
    """
  )
  fun move(
    playlistId: String,
    fromPosition: Int,
    toPosition: Int,
  )

  @Transaction
  @Query("DELETE FROM playlist_song_map WHERE playlistId = :playlistId")
  fun clearPlaylist(playlistId: String)

  @Transaction
  @Query("SELECT * FROM artist WHERE name = :name")
  fun artistByName(name: String): ArtistEntity?

  @Query("SELECT * FROM artist WHERE id = :id LIMIT 1") fun getArtistById(id: String): ArtistEntity?

  @Insert(onConflict = OnConflictStrategy.IGNORE) fun insert(song: SongEntity): Long

  @Insert(onConflict = OnConflictStrategy.IGNORE) fun insert(artist: ArtistEntity)

  @Insert(onConflict = OnConflictStrategy.IGNORE) fun insert(album: AlbumEntity): Long

  @Insert(onConflict = OnConflictStrategy.IGNORE) fun insert(playlist: PlaylistEntity)

  @Insert(onConflict = OnConflictStrategy.IGNORE) fun insertInternal(map: SongArtistMap)

  fun insert(map: SongArtistMap) = insertSafely { insertInternal(map) }

  @Insert(onConflict = OnConflictStrategy.IGNORE) fun insertInternal(map: SongAlbumMap)

  fun insert(map: SongAlbumMap) = insertSafely { insertInternal(map) }

  @Insert(onConflict = OnConflictStrategy.IGNORE) fun insertInternal(map: AlbumArtistMap)

  fun insert(map: AlbumArtistMap) = insertSafely { insertInternal(map) }

  @Insert(onConflict = OnConflictStrategy.IGNORE) fun insertInternal(map: PlaylistSongMap)

  fun insert(map: PlaylistSongMap) = insertSafely { insertInternal(map) }

  @Insert(onConflict = OnConflictStrategy.REPLACE) fun insert(searchHistory: SearchHistory)

  @Insert(onConflict = OnConflictStrategy.IGNORE) fun insert(event: Event)

  @Insert(onConflict = OnConflictStrategy.IGNORE) fun insertInternal(map: RelatedSongMap)

  fun insert(map: RelatedSongMap) = insertSafely { insertInternal(map) }

  @Insert(onConflict = OnConflictStrategy.IGNORE) fun insert(playCountEntity: PlayCountEntity): Long

  @Transaction
  fun insert(
    mediaMetadata: MediaMetadata,
    block: (SongEntity) -> SongEntity = { it },
  ) {
    if (insert(mediaMetadata.toSongEntity().let(block)) == -1L) return
    linkSongArtists(mediaMetadata.id, mediaMetadata.artists)
  }

  @Transaction
  fun insert(albumPage: AlbumPage) {
    val insertedId =
      insert(
        AlbumEntity(
          id = albumPage.album.browseId,
          playlistId = albumPage.album.playlistId,
          title = albumPage.album.title,
          year = albumPage.album.year,
          thumbnailUrl = albumPage.album.thumbnail,
          songCount = albumPage.songs.size,
          duration = albumPage.songs.sumOf { it.duration ?: 0 },
          explicit = albumPage.album.explicit || albumPage.songs.any { it.explicit },
          description = albumPage.description,
        )
      )
    if (insertedId == -1L) return

    upsertAlbumSongs(albumPage)
    linkAlbumArtists(albumPage.album.browseId, albumPage.album.artists)
  }

  @Transaction
  fun update(
    song: Song,
    mediaMetadata: MediaMetadata,
  ) {
    update(
      song.song.copy(
        title = mediaMetadata.title,
        duration = mediaMetadata.duration,
        thumbnailUrl = mediaMetadata.thumbnailUrl,
        albumId = mediaMetadata.album?.id,
        albumName = mediaMetadata.album?.title,
        libraryAddToken = mediaMetadata.libraryAddToken,
        libraryRemoveToken = mediaMetadata.libraryRemoveToken,
      )
    )
    songArtistMap(song.id).forEach(::delete)
    linkSongArtists(song.id, mediaMetadata.artists)
  }

  @Update fun update(song: SongEntity)

  @Update fun update(artist: ArtistEntity)

  @Update fun update(album: AlbumEntity)

  @Update fun update(playlist: PlaylistEntity)

  @Update fun update(map: PlaylistSongMap)

  @Transaction
  fun update(artist: ArtistEntity, artistPage: ArtistPage) {
    update(
      artist.copy(
        name = artistPage.artist.title,
        thumbnailUrl = artistPage.artist.thumbnail?.resize(544, 544),
        lastUpdateTime = LocalDateTime.now(),
      )
    )
  }

  @Transaction
  fun update(
    album: AlbumEntity,
    albumPage: AlbumPage,
    artists: List<ArtistEntity>? = emptyList(),
  ) {
    update(
      album.copy(
        id = albumPage.album.browseId,
        playlistId = albumPage.album.playlistId,
        title = albumPage.album.title,
        year = albumPage.album.year,
        thumbnailUrl = albumPage.album.thumbnail,
        songCount = albumPage.songs.size,
        duration = albumPage.songs.sumOf { it.duration ?: 0 },
        explicit = albumPage.album.explicit || albumPage.songs.any { it.explicit },
        description = albumPage.description ?: album.description,
      )
    )
    if (artists?.size != albumPage.album.artists?.size) {
      artists?.forEach(::delete)
    }
    upsertAlbumSongs(albumPage)

    if (albumPage.album.artists != null) {
      albumArtistMaps(album.id).forEach(::delete)
      linkAlbumArtists(albumPage.album.browseId, albumPage.album.artists)
    }
  }

  @Update
  fun update(playlistEntity: PlaylistEntity, playlistItem: PlaylistItem) {
    update(
      playlistEntity.copy(
        name = playlistItem.title,
        browseId = playlistItem.id,
        thumbnailUrl = playlistItem.thumbnail,
        isEditable = playlistItem.isEditable,
        remoteSongCount =
          playlistItem.songCountText?.let { SONG_COUNT_REGEX.find(it)?.value?.toIntOrNull() },
        playEndpointParams = playlistItem.playEndpoint?.params,
        shuffleEndpointParams = playlistItem.shuffleEndpoint?.params,
        radioEndpointParams = playlistItem.radioEndpoint?.params,
      )
    )
  }

  @Upsert fun upsert(map: SongAlbumMap)

  @Upsert fun upsert(lyrics: LyricsEntity)

  @Upsert fun upsert(format: FormatEntity)

  @Query("DELETE FROM format WHERE id = :id") fun deleteFormat(id: String)

  @Upsert fun upsert(beatInfo: BeatInfoEntity)

  @Query("SELECT * FROM beat_info WHERE songId = :songId")
  fun beatInfo(songId: String): BeatInfoEntity?

  @Upsert fun upsert(song: SongEntity)

  @Delete fun delete(song: SongEntity)

  @Delete fun delete(songArtistMap: SongArtistMap)

  @Delete fun delete(artist: ArtistEntity)

  @Delete fun delete(album: AlbumEntity)

  @Delete fun delete(albumArtistMap: AlbumArtistMap)

  @Delete fun delete(playlist: PlaylistEntity)

  @Delete fun delete(playlistSongMap: PlaylistSongMap)

  @Query("DELETE FROM playlist WHERE browseId = :browseId") fun deletePlaylistById(browseId: String)

  @Delete fun delete(lyrics: LyricsEntity)

  @Delete fun delete(searchHistory: SearchHistory)

  @Delete fun delete(event: Event)

  @Transaction
  @Query("SELECT * FROM playlist_song_map WHERE songId = :songId")
  fun playlistSongMaps(songId: String): List<PlaylistSongMap>

  @Transaction
  @Query(
    "SELECT * FROM playlist_song_map WHERE playlistId = :playlistId AND position >= :from ORDER BY position"
  )
  fun playlistSongMaps(
    playlistId: String,
    from: Int,
  ): List<PlaylistSongMap>

  @RawQuery fun raw(supportSQLiteQuery: SupportSQLiteQuery): Int

  fun checkpoint() {
    raw("PRAGMA wal_checkpoint(FULL)".toSQLiteQuery())
  }

  @Transaction
  @Query("SELECT * FROM song WHERE isLocal = 1 ORDER BY title COLLATE NOCASE, id")
  fun localSongs(): Flow<List<Song>>

  @Query("SELECT id FROM song WHERE isLocal = 1") suspend fun localSongIds(): List<String>

  @Query("DELETE FROM song WHERE isLocal = 1") fun clearLocalSongs()

  @Query(
    "DELETE FROM album WHERE isLocal = 1 AND id NOT IN (SELECT DISTINCT albumId FROM song WHERE isLocal = 1 AND albumId IS NOT NULL)"
  )
  fun pruneLocalAlbums()

  @Query(
    "DELETE FROM artist WHERE isLocal = 1 AND id NOT IN (SELECT DISTINCT song_artist_map.artistId FROM song_artist_map JOIN song ON song_artist_map.songId = song.id WHERE song.isLocal = 1)"
  )
  fun pruneLocalArtists()

  @Query("SELECT * FROM artist WHERE id IN (:ids)")
  suspend fun getArtistEntitiesByIds(ids: List<String>): List<ArtistEntity>

  @Query("SELECT * FROM album WHERE id IN (:ids)")
  suspend fun getAlbumEntitiesByIds(ids: List<String>): List<AlbumEntity>

  @Query("DELETE FROM song_album_map WHERE songId = :songId")
  fun deleteSongAlbumMaps(songId: String)

  @Query("DELETE FROM format WHERE id NOT IN (SELECT id FROM song)") fun pruneFormats()

  @Query("DELETE FROM playCount WHERE song NOT IN (SELECT id FROM song)") fun prunePlayCounts()

  @Query("DELETE FROM lyrics WHERE id NOT IN (SELECT id FROM song)") fun pruneOrphanedLyrics()

  @Query("DELETE FROM beat_info WHERE songId NOT IN (SELECT id FROM song)") fun pruneOrphanedBeatInfo()

  fun compactWalAndOptimize() {
    raw("PRAGMA wal_checkpoint(TRUNCATE)".toSQLiteQuery())
    raw("PRAGMA optimize".toSQLiteQuery())
  }

  @Query("DELETE FROM song WHERE id IN (:songIds)") fun deleteSongsByIds(songIds: List<String>)

  @Query("DELETE FROM song_artist_map WHERE songId = :songId")
  fun deleteSongArtistMaps(songId: String)

  @Query("DELETE FROM album_artist_map WHERE albumId IN (:albumIds)")
  fun deleteAlbumArtistMapsByAlbumIds(albumIds: List<String>)

  @Query(
    "SELECT COALESCE(SUM(playTime), 0) FROM event WHERE timestamp >= :fromTimeStamp AND timestamp < :toTimeStamp"
  )
  fun getPlayTimeForDay(fromTimeStamp: Long, toTimeStamp: Long): Flow<Long>

  @Query(
    "SELECT COALESCE(SUM(playTime), 0) FROM event WHERE timestamp >= :fromTimeStamp AND timestamp < :toTimeStamp"
  )
  fun getSongsPlayTimeForDay(
    fromTimeStamp: Long,
    toTimeStamp: Long,
  ): Flow<Long>

  @Query(
    "SELECT COALESCE(SUM(playTime), 0) FROM event WHERE timestamp >= :fromTimeStamp AND timestamp < :toTimeStamp"
  )
  fun getArtistPlayTimeForDay(
    fromTimeStamp: Long,
    toTimeStamp: Long,
  ): Flow<Long>

  @Query(
    "SELECT COALESCE(SUM(playTime), 0) FROM event WHERE timestamp >= :fromTimeStamp AND timestamp < :toTimeStamp"
  )
  fun getAlbumPlayTimeForDay(
    fromTimeStamp: Long,
    toTimeStamp: Long,
  ): Flow<Long>
}

private val SONG_COUNT_REGEX = Regex("""\d+""")

private fun primaryCollator(): Collator =
  Collator.getInstance(Locale.getDefault()).apply { strength = Collator.PRIMARY }

private fun List<Song>.sortedBySongTitle(): List<Song> {
  val collator = primaryCollator()
  return sortedWith(compareBy(collator) { it.song.title })
}

private fun List<Song>.sortedByArtistName(): List<Song> {
  val collator = primaryCollator()
  return sortedWith(compareBy(collator) { song -> song.artists.joinToString("") { it.name } })
}

private fun List<Song>.sortedByArtistAndAlbum(): List<Song> =
  sortedByArtistName()
    .groupBy { it.album?.title }
    .flatMap { (_, songsByAlbum) ->
      songsByAlbum.sortedBy { song -> song.artists.joinToString("") { it.name } }
    }

private fun List<Album>.sortedByAlbumTitle(): List<Album> {
  val collator = primaryCollator()
  return sortedWith(compareBy(collator) { it.album.title })
}

private fun List<Album>.sortedByAlbumArtists(): List<Album> {
  val collator = primaryCollator()
  return sortedWith(compareBy(collator) { album -> album.artists.joinToString("") { it.name } })
}

private inline fun sortSongsFlow(
  sortType: SongSortType,
  descending: Boolean,
  byCreateDate: () -> Flow<List<Song>>,
  byName: () -> Flow<List<Song>>,
  byArtist: () -> Flow<List<Song>>,
  byPlayTime: () -> Flow<List<Song>>,
): Flow<List<Song>> =
  when (sortType) {
    SongSortType.CREATE_DATE -> byCreateDate()
    SongSortType.NAME -> byName().map { it.sortedBySongTitle() }
    SongSortType.ARTIST -> byArtist()
    SongSortType.PLAY_TIME -> byPlayTime()
  }.map { it.reversed(descending) }

private inline fun sortArtistsFlow(
  sortType: ArtistSortType,
  descending: Boolean,
  byCreateDate: () -> Flow<List<Artist>>,
  byName: () -> Flow<List<Artist>>,
  bySongCount: () -> Flow<List<Artist>>,
  byPlayTime: () -> Flow<List<Artist>>,
): Flow<List<Artist>> =
  when (sortType) {
    ArtistSortType.CREATE_DATE -> byCreateDate()
    ArtistSortType.NAME -> byName()
    ArtistSortType.SONG_COUNT -> bySongCount()
    ArtistSortType.PLAY_TIME -> byPlayTime()
  }.map { artists ->
    artists.filter { it.artist.isYouTubeArtist || it.artist.isLocal }.reversed(descending)
  }

private inline fun sortAlbumsFlow(
  sortType: AlbumSortType,
  descending: Boolean,
  byCreateDate: () -> Flow<List<Album>>,
  byName: () -> Flow<List<Album>>,
  byYear: () -> Flow<List<Album>>,
  bySongCount: () -> Flow<List<Album>>,
  byLength: () -> Flow<List<Album>>,
  byPlayTime: () -> Flow<List<Album>>,
): Flow<List<Album>> =
  when (sortType) {
    AlbumSortType.CREATE_DATE -> byCreateDate()
    AlbumSortType.NAME -> byName().map { it.sortedByAlbumTitle() }
    AlbumSortType.ARTIST -> byCreateDate().map { it.sortedByAlbumArtists() }
    AlbumSortType.YEAR -> byYear()
    AlbumSortType.SONG_COUNT -> bySongCount()
    AlbumSortType.LENGTH -> byLength()
    AlbumSortType.PLAY_TIME -> byPlayTime()
  }.map { it.reversed(descending) }

private inline fun insertSafely(block: () -> Unit) {
  try {
    block()
  } catch (e: Exception) {
    e.printStackTrace()
  }
}

private fun DatabaseDao.linkSongArtists(songId: String, artists: List<MediaMetadata.Artist>) {
  artists.forEachIndexed { index, artist ->
    val artistId = artist.id ?: artistByName(artist.name)?.id ?: ArtistEntity.generateArtistId()
    insert(ArtistEntity(id = artistId, name = artist.name, channelId = artist.id))
    insert(SongArtistMap(songId = songId, artistId = artistId, position = index))
  }
}

private fun DatabaseDao.upsertAlbumSongs(albumPage: AlbumPage) {
  albumPage.songs
    .map(SongItem::toMediaMetadata)
    .onEach(::insert)
    .onEach { metadata ->
      getSongByIdBlocking(metadata.id)?.let { existingSong -> update(existingSong, metadata) }
    }
    .mapIndexed { index, song ->
      SongAlbumMap(songId = song.id, albumId = albumPage.album.browseId, index = index)
    }
    .forEach(::upsert)
}

private fun DatabaseDao.linkAlbumArtists(albumId: String, artists: List<InnerTubeArtist>?) {
  artists
    ?.map { artist ->
      ArtistEntity(
        id = artist.id ?: artistByName(artist.name)?.id ?: ArtistEntity.generateArtistId(),
        name = artist.name,
      )
    }
    ?.onEach(::insert)
    ?.mapIndexed { index, artist ->
      AlbumArtistMap(albumId = albumId, artistId = artist.id, order = index)
    }
    ?.forEach(::insert)
}
