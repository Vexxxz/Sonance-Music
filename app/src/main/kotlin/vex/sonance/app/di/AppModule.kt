package vex.sonance.app.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.media3.database.DatabaseProvider
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.Executors
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import timber.log.Timber
import vex.sonance.app.constants.MaxSongCacheSizeKey
import vex.sonance.app.db.InternalDatabase
import vex.sonance.app.db.MIGRATION_1_2
import vex.sonance.app.db.MIGRATION_21_24
import vex.sonance.app.db.MIGRATION_22_24
import vex.sonance.app.db.MIGRATION_24_25
import vex.sonance.app.db.MIGRATION_27_28
import vex.sonance.app.db.MIGRATION_28_29
import vex.sonance.app.db.MIGRATION_29_30
import vex.sonance.app.db.MIGRATION_31_32
import vex.sonance.app.db.MIGRATION_36_37
import vex.sonance.app.db.MIGRATION_37_38
import vex.sonance.app.db.MIGRATION_38_39
import vex.sonance.app.db.MIGRATION_39_40
import vex.sonance.app.db.MIGRATION_40_41
import vex.sonance.app.db.MIGRATION_41_42
import vex.sonance.app.db.MIGRATION_42_43
import vex.sonance.app.db.MIGRATION_43_44
import vex.sonance.app.db.MIGRATION_44_45
import vex.sonance.app.db.MIGRATION_45_46
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.generate.GenerationStatus
import vex.sonance.app.generate.LocalTasteEngine
import vex.sonance.app.generate.RealGenerationStatus
import vex.sonance.app.generate.RecommendationEngine
import vex.sonance.app.listentogether.ListenTogetherClient
import vex.sonance.app.listentogether.ListenTogetherManager
import vex.sonance.app.playback.DynamicLruCacheEvictor
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.app.utils.lastfm.LastFmTasteApi
import vex.sonance.app.utils.lastfm.RealLastFmTasteApi

/** Application-scoped Hilt dependency bindings for database, caches, taste engine, and sync. */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

  private const val DEFAULT_CACHE_SIZE_MB = 128
  private const val DB_EXECUTOR_THREADS = 4

  @Provides
  @Singleton
  @ApplicationScope
  fun provideApplicationScope(): CoroutineScope =
    CoroutineScope(SupervisorJob() + Dispatchers.Default)

  @Singleton @Provides fun provideDao(database: InternalDatabase) = database.dao

  @Singleton
  @Provides
  fun provideSongPlayStatsDao(database: InternalDatabase) = database.songPlayStatsDao

  @Singleton
  @Provides
  fun provideRecommendationExclusionDao(database: InternalDatabase) =
    database.recommendationExclusionDao

  @Singleton
  @Provides
  fun provideTasteProfileDao(database: InternalDatabase) = database.tasteProfileDao

  @Singleton @Provides fun provideLastFmTasteApi(api: RealLastFmTasteApi): LastFmTasteApi = api

  @Singleton
  @Provides
  fun providePreferencesDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
    context.dataStore

  @Singleton
  @Provides
  fun provideGenerationStatus(status: RealGenerationStatus): GenerationStatus = status

  @Singleton
  @Provides
  fun provideLocalTasteEngine(recommendationEngine: RecommendationEngine): LocalTasteEngine =
    recommendationEngine

  @Singleton
  @Provides
  fun provideDatabase(internalDatabase: InternalDatabase): MusicDatabase =
    MusicDatabase(internalDatabase)

  @Singleton
  @Provides
  fun provideInternalDatabase(@ApplicationContext context: Context): InternalDatabase =
    Room.databaseBuilder(context, InternalDatabase::class.java, InternalDatabase.DB_NAME)
      .addMigrations(
        MIGRATION_1_2,
        MIGRATION_21_24,
        MIGRATION_22_24,
        MIGRATION_24_25,
        MIGRATION_27_28,
        MIGRATION_28_29,
        MIGRATION_29_30,
        MIGRATION_31_32,
        MIGRATION_36_37,
        MIGRATION_37_38,
        MIGRATION_38_39,
        MIGRATION_39_40,
        MIGRATION_40_41,
        MIGRATION_41_42,
        MIGRATION_42_43,
        MIGRATION_43_44,
        MIGRATION_44_45,
        MIGRATION_45_46,
      )
      .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
      .setTransactionExecutor(Executors.newFixedThreadPool(DB_EXECUTOR_THREADS))
      .setQueryExecutor(Executors.newFixedThreadPool(DB_EXECUTOR_THREADS))
      .addCallback(createDatabaseCallback())
      .build()

  @Singleton
  @Provides
  fun provideDatabaseProvider(@ApplicationContext context: Context): DatabaseProvider =
    StandaloneDatabaseProvider(context)

  @Singleton
  @Provides
  fun providePlayerCacheEvictor(@ApplicationContext context: Context): DynamicLruCacheEvictor {
    val cacheSizeMb = context.dataStore[MaxSongCacheSizeKey] ?: DEFAULT_CACHE_SIZE_MB
    val maxBytes = if (cacheSizeMb < 0) Long.MAX_VALUE else cacheSizeMb * 1024L * 1024L
    return DynamicLruCacheEvictor(maxBytes)
  }

  @Singleton
  @Provides
  @PlayerCache
  fun providePlayerCache(
    @ApplicationContext context: Context,
    databaseProvider: DatabaseProvider,
    evictor: DynamicLruCacheEvictor,
  ): SimpleCache = SimpleCache(context.cacheDir.resolve("exoplayer"), evictor, databaseProvider)

  @Singleton
  @Provides
  @DownloadCache
  fun provideDownloadCache(
    @ApplicationContext context: Context,
    databaseProvider: DatabaseProvider,
  ): SimpleCache =
    SimpleCache(context.filesDir.resolve("download"), NoOpCacheEvictor(), databaseProvider)

  @Singleton
  @Provides
  fun provideListenTogetherClient(@ApplicationContext context: Context): ListenTogetherClient =
    ListenTogetherClient(context)

  @Singleton
  @Provides
  fun provideListenTogetherManager(
    @ApplicationContext context: Context,
    client: ListenTogetherClient,
  ): ListenTogetherManager = ListenTogetherManager(client, context)

  private fun createDatabaseCallback(): RoomDatabase.Callback =
    object : RoomDatabase.Callback() {
      override fun onOpen(db: SupportSQLiteDatabase) {
        super.onOpen(db)
        configureSqlitePragmas(db)
      }
    }

  private fun configureSqlitePragmas(db: SupportSQLiteDatabase) {
    try {
      db.query("PRAGMA busy_timeout = 60000").close()
      db.query("PRAGMA cache_size = -16000").close()
      db.query("PRAGMA wal_autocheckpoint = 1000").close()
      db.query("PRAGMA synchronous = NORMAL").close()
      db.execSQL(
        "DELETE FROM format WHERE (codecs = 'alac' OR bitrate = 1411200) AND id NOT LIKE 'local_%'"
      )
    } catch (e: Exception) {
      Timber.tag("MusicDatabase").e(e, "Failed to set PRAGMA settings")
    }
  }
}
