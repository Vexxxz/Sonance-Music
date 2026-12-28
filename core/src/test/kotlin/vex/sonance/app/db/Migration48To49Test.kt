package vex.sonance.app.db

import android.database.sqlite.SQLiteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class Migration48To49Test {
  private lateinit var db: SQLiteDatabase

  @Before
  fun setup() {
    db = SQLiteDatabase.create(null)

    // Pre-populate v48 format table (without bitDepth)
    db.execSQL(
      """
      CREATE TABLE format (
        id TEXT PRIMARY KEY NOT NULL,
        itag INTEGER NOT NULL,
        mimeType TEXT NOT NULL,
        codecs TEXT NOT NULL,
        bitrate INTEGER NOT NULL,
        sampleRate INTEGER,
        contentLength INTEGER NOT NULL,
        loudnessDb REAL,
        perceptualLoudnessDb REAL,
        playbackUrl TEXT
      )
      """
        .trimIndent()
    )

    // Insert sample v48 data
    db.execSQL(
      """
      INSERT INTO format (id, itag, mimeType, codecs, bitrate, sampleRate, contentLength, loudnessDb, perceptualLoudnessDb, playbackUrl)
      VALUES ('sample_song_1', 0, 'audio/flac', 'flac', 1411000, 44100, 0, NULL, NULL, NULL)
      """
        .trimIndent()
    )
  }

  @After
  fun teardown() {
    db.close()
  }

  @Test
  fun testMigrationAddsBitDepthColumnAndPreservesExistingData() {
    // Run migration 48 -> 49
    MIGRATION_48_49.migrate(db.toSupportSQLiteDatabase())

    // 1. Verify existing row is preserved and has null bitDepth
    val existingCursor = db.rawQuery("SELECT * FROM format WHERE id = 'sample_song_1'", null)
    assertTrue("format row should exist", existingCursor.moveToFirst())
    assertEquals(
      "audio/flac",
      existingCursor.getString(existingCursor.getColumnIndexOrThrow("mimeType")),
    )
    assertEquals("flac", existingCursor.getString(existingCursor.getColumnIndexOrThrow("codecs")))
    assertEquals(44100, existingCursor.getInt(existingCursor.getColumnIndexOrThrow("sampleRate")))
    assertTrue(
      "bitDepth should be null for existing rows",
      existingCursor.isNull(existingCursor.getColumnIndexOrThrow("bitDepth")),
    )
    existingCursor.close()

    // 2. Insert new row with Hi-Res metadata (24-bit / 176400 Hz)
    db.execSQL(
      """
      INSERT INTO format (id, itag, mimeType, codecs, bitrate, sampleRate, contentLength, loudnessDb, perceptualLoudnessDb, playbackUrl, bitDepth)
      VALUES ('hires_song_2', 0, 'audio/flac', 'flac', 0, 176400, 0, NULL, NULL, NULL, 24)
      """
        .trimIndent()
    )

    val hiresCursor = db.rawQuery("SELECT * FROM format WHERE id = 'hires_song_2'", null)
    assertTrue("hires format row should exist", hiresCursor.moveToFirst())
    assertEquals(176400, hiresCursor.getInt(hiresCursor.getColumnIndexOrThrow("sampleRate")))
    assertEquals(24, hiresCursor.getInt(hiresCursor.getColumnIndexOrThrow("bitDepth")))
    assertEquals(0, hiresCursor.getInt(hiresCursor.getColumnIndexOrThrow("bitrate")))
    hiresCursor.close()
  }
}
