package vex.sonance.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import coil3.request.allowHardware
import coil3.request.crossfade
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.HiltAndroidApp
import java.io.File
import java.net.Authenticator
import java.net.InetAddress
import java.net.PasswordAuthentication
import java.net.Proxy
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import timber.log.Timber
import vex.sonance.app.backup.AutoBackupManager
import vex.sonance.app.backup.AutoBackupWorker
import vex.sonance.app.constants.AccountChannelHandleKey
import vex.sonance.app.constants.AccountEmailKey
import vex.sonance.app.constants.AccountNameKey
import vex.sonance.app.constants.AppLanguageKey
import vex.sonance.app.constants.AutoBackupEnabledKey
import vex.sonance.app.constants.ContentCountryKey
import vex.sonance.app.constants.ContentLanguageKey
import vex.sonance.app.constants.CountryCodeToName
import vex.sonance.app.constants.DataSaverEnabledKey
import vex.sonance.app.constants.DataSyncIdKey
import vex.sonance.app.constants.InnerTubeAuthUserKey
import vex.sonance.app.constants.InnerTubeCookieKey
import vex.sonance.app.constants.IpVersionKey
import vex.sonance.app.constants.LanguageCodeToName
import vex.sonance.app.constants.MaxImageCacheSizeKey
import vex.sonance.app.constants.PlaybackEngine
import vex.sonance.app.constants.PlaybackEngineKey
import vex.sonance.app.constants.ProxyEnabledKey
import vex.sonance.app.constants.ProxyPasswordKey
import vex.sonance.app.constants.ProxyTypeKey
import vex.sonance.app.constants.ProxyUrlKey
import vex.sonance.app.constants.ProxyUsernameKey
import vex.sonance.app.constants.SYSTEM_DEFAULT
import vex.sonance.app.constants.SonanceThemeKey
import vex.sonance.app.constants.UseLoginForBrowse
import vex.sonance.app.constants.VisitorDataKey
import vex.sonance.app.di.ApplicationScope
import vex.sonance.app.extensions.toEnum
import vex.sonance.app.extensions.toInetSocketAddress
import vex.sonance.app.ui.theme.SonanceThemeId
import vex.sonance.app.system.changelog.archiveBundledChangelog
import vex.sonance.app.system.updater.cleanupInstalledOrStaleUpdates
import vex.sonance.app.utils.AppContextHolder
import vex.sonance.app.utils.CrashHandler
import vex.sonance.app.utils.IconUtils
import vex.sonance.app.utils.InnerTubeXResolver
import vex.sonance.app.utils.LocalAlbumArtFetcher
import vex.sonance.app.utils.NewEpisodesWorker
import vex.sonance.app.utils.YTPlayerUtils
import vex.sonance.app.utils.YouTubeThumbnailFallbackInterceptor
import vex.sonance.app.utils.cipher.CipherDeobfuscator
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.lastfm.LastFM
import vex.sonance.app.utils.reportException
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.IpVersion
import vex.sonance.innertube.models.YouTubeLocale
import vex.sonance.innertube.utils.sanitizeDataSyncId
import vex.sonance.kugou.KuGou

/**
 * Application entry point for Sonance. Coordinates process-level crash handling, WorkManager
 * configuration, Coil image caching, and reactive synchronization of InnerTube/Last.fm settings.
 */
@HiltAndroidApp
class App : Application(), SingletonImageLoader.Factory, Configuration.Provider {

  @Inject @ApplicationScope lateinit var applicationScope: CoroutineScope

  override val workManagerConfiguration: Configuration
    get() =
      Configuration.Builder()
        .setMinimumLoggingLevel(
          if (BuildConfig.DEBUG) android.util.Log.DEBUG else android.util.Log.ERROR
        )
        .build()

  override fun startForegroundService(service: Intent): android.content.ComponentName? =
    try {
      super.startForegroundService(service)
    } catch (e: Exception) {
      if (
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
          e is android.app.ForegroundServiceStartNotAllowedException
      ) {
        Timber.e(e, "Suppressed ForegroundServiceStartNotAllowedException in App")
        null
      } else {
        throw e
      }
    }

  private fun currentProcessName(): String? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      return getProcessName()
    }
    val pid = android.os.Process.myPid()
    val manager = getSystemService(ACTIVITY_SERVICE) as? android.app.ActivityManager
    return manager?.runningAppProcesses?.firstOrNull { it.pid == pid }?.processName
  }

  private fun isCrashProcess(): Boolean = currentProcessName() == "$packageName:crash"

  private fun isMainProcess(): Boolean {
    val processName = currentProcessName()
    return processName == null || processName == packageName
  }

  override fun onCreate() {
    super.onCreate()
    CrashHandler.install(this)

    if (isCrashProcess() || !isMainProcess()) return

    initializeMainProcess()
  }

  private fun initializeMainProcess() {
    AppContextHolder.initialize(this)
    registerForegroundObserver()
    NewEpisodesWorker.schedule(this)
    CipherDeobfuscator.initialize(this)

    if (BuildConfig.DEBUG) {
      Timber.plant(Timber.DebugTree())
    }

    applicationScope.launch(Dispatchers.IO) {
      imageCacheLimitMb = readImageCacheLimitMb()
      val justUpgraded = cleanupInstalledOrStaleUpdates(this@App)
      cleanupLegacyFilesDirCaches(filesDir)
      trimTransientCacheDir(cacheDir, purgeAllTransient = justUpgraded)
      archiveBundledChangelog(this@App)
      runCatching {
        val db =
          EntryPointAccessors.fromApplication(this@App, AutoBackupWorker.Dependencies::class.java)
            .database()
        db.pruneFormats()
        db.prunePlayCounts()
        db.pruneOrphanedLyrics()
        db.pruneOrphanedBeatInfo()
        db.compactWalAndOptimize()
      }
    }

    applicationScope.launch(Dispatchers.IO) { warmUpYouTubeDns() }
    applicationScope.launch(Dispatchers.IO) {
      val autoBackupEnabled =
        runCatching { dataStore.data.first()[AutoBackupEnabledKey] ?: true }.getOrDefault(true)
      val deps =
        EntryPointAccessors.fromApplication(this@App, AutoBackupWorker.Dependencies::class.java)
      val driveEnabled = deps.driveAuthStore().state.value.driveAutoBackupEnabled
      if (autoBackupEnabled || driveEnabled) {
        AutoBackupManager.scheduleWorker(this@App)
      }
    }

    applicationScope.launch {
      initializeSettings()
      InnerTubeXResolver.init(this@App)
      observeSettingsChanges()
    }
  }

  private fun registerForegroundObserver() {
    ProcessLifecycleOwner.get()
      .lifecycle
      .addObserver(
        object : DefaultLifecycleObserver {
          override fun onStart(owner: LifecycleOwner) {
            _isAppInForeground.value = true
          }

          override fun onStop(owner: LifecycleOwner) {
            _isAppInForeground.value = false
            IconUtils.flushPendingIconSync(this@App)
            applicationScope.launch(Dispatchers.IO) {
              val deps =
                EntryPointAccessors.fromApplication(this@App, AutoBackupWorker.Dependencies::class.java)
              AutoBackupManager.backupIfDue(
                context = this@App,
                database = deps.database(),
                driveClient = deps.driveClient(),
                authStore = deps.driveAuthStore(),
              )
            }
          }
        }
      )
  }

  private fun warmUpYouTubeDns() {
    listOf("music.youtube.com", "youtubei.googleapis.com", "googlevideo.com").forEach { host ->
      runCatching { InetAddress.getByName(host) }
    }
  }

  private suspend fun readImageCacheLimitMb(): Int =
    dataStore.data
      .map { prefs -> runCatching { prefs[MaxImageCacheSizeKey] }.getOrNull() ?: 32 }
      .first()

  private suspend fun initializeSettings() {
    val settings = dataStore.data.first()
    val systemLocale = Locale.getDefault()

    val storedThemeId = SonanceThemeId.fromString(settings[SonanceThemeKey])
    IconUtils.syncIconState(this, IconUtils.iconForTheme(storedThemeId))

    YouTube.locale =
      resolveYouTubeLocale(
        contentCountry = settings[ContentCountryKey],
        contentLanguage = settings[ContentLanguageKey],
        appLanguage = null,
        systemLocale = systemLocale,
      )

    if (systemLocale.language == "zh-TW") {
      KuGou.useTraditionalChinese = true
    }

    if (settings[ProxyEnabledKey] == true) {
      configureProxy(settings)
    }

    dataSaverEnabledCached = settings[DataSaverEnabledKey] ?: false
    YouTube.useLoginForBrowse = settings[UseLoginForBrowse] ?: true
    YouTube.authUser = settings[InnerTubeAuthUserKey] ?: "0"
    YouTube.ipVersion =
      settings[IpVersionKey]?.toEnum(defaultValue = IpVersion.AUTO) ?: IpVersion.AUTO
    YTPlayerUtils.playbackEngine =
      settings[PlaybackEngineKey]?.let { name ->
        runCatching { PlaybackEngine.valueOf(name) }.getOrNull()
      } ?: PlaybackEngine.AUTO

    ensureUpdateNotificationChannel()
  }

  private suspend fun configureProxy(settings: Preferences) {
    val username = settings[ProxyUsernameKey].orEmpty()
    val password = settings[ProxyPasswordKey].orEmpty()
    val type = settings[ProxyTypeKey].toEnum(defaultValue = Proxy.Type.HTTP)

    if (username.isNotEmpty() || password.isNotEmpty()) {
      if (type == Proxy.Type.HTTP) {
        YouTube.proxyAuth = Credentials.basic(username, password)
      } else {
        Authenticator.setDefault(
          object : Authenticator() {
            override fun getPasswordAuthentication(): PasswordAuthentication =
              PasswordAuthentication(username, password.toCharArray())
          }
        )
      }
    }

    try {
      settings[ProxyUrlKey]?.let { YouTube.proxy = Proxy(type, it.toInetSocketAddress()) }
    } catch (e: Exception) {
      withContext(Dispatchers.Main) {
        Toast.makeText(this@App, getString(R.string.failed_to_parse_proxy), Toast.LENGTH_SHORT)
          .show()
      }
      reportException(e)
    }
  }

  private fun ensureUpdateNotificationChannel() {
    val channel =
      NotificationChannel(
          "updates",
          getString(R.string.update_channel_name),
          NotificationManager.IMPORTANCE_DEFAULT,
        )
        .apply { description = getString(R.string.update_channel_desc) }
    getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
  }

  private fun observeSettingsChanges() {
    LastFM.initialize(
      apiKey = BuildConfig.LASTFM_API_KEY.ifEmpty { "" },
      secret = BuildConfig.LASTFM_SECRET.ifEmpty { "" },
    )

    observePreferenceFlow(VisitorDataKey) { visitorData ->
      YouTube.visitorData =
        visitorData?.takeIf { it != "null" }
          ?: YouTube.visitorData().getOrNull()?.also { fresh ->
            dataStore.edit { it[VisitorDataKey] = fresh }
          }
    }

    observePreferenceFlow(DataSyncIdKey) { dataSyncId ->
      YouTube.dataSyncId = dataSyncId?.let(::sanitizeDataSyncId)?.ifBlank { null }
    }

    observePreferenceFlow(InnerTubeAuthUserKey) { authUser ->
      YouTube.authUser = authUser ?: "0"
    }

    observePreferenceFlow(InnerTubeCookieKey) { cookie ->
      try {
        YouTube.cookie = cookie
        InnerTubeXResolver.onSessionChanged()
      } catch (e: Exception) {
        Timber.e(e, "Could not parse cookie. Clearing existing cookie.")
        forgetAccount(this@App)
      }
    }

    observePreferenceFlow(IpVersionKey) { ipVersion ->
      YouTube.ipVersion = ipVersion?.toEnum(defaultValue = IpVersion.AUTO) ?: IpVersion.AUTO
    }

    observePreferenceFlow(DataSaverEnabledKey) { enabled ->
      dataSaverEnabledCached = enabled ?: false
    }

    applicationScope.launch(Dispatchers.IO) {
      dataStore.data
        .map { prefs ->
          Triple(
            runCatching { prefs[ContentCountryKey] }.getOrNull(),
            runCatching { prefs[ContentLanguageKey] }.getOrNull(),
            runCatching { prefs[AppLanguageKey] }.getOrNull(),
          )
        }
        .distinctUntilChanged()
        .collect { (contentCountry, contentLanguage, appLanguage) ->
          YouTube.locale =
            resolveYouTubeLocale(
              contentCountry = contentCountry,
              contentLanguage = contentLanguage,
              appLanguage = appLanguage,
              systemLocale = Locale.getDefault(),
            )
        }
    }
  }

  private fun <T> observePreferenceFlow(
    key: Preferences.Key<T>,
    onEach: suspend (T?) -> Unit,
  ) {
    applicationScope.launch(Dispatchers.IO) {
      dataStore.data
        .map { prefs -> runCatching { prefs[key] }.getOrNull() }
        .distinctUntilChanged()
        .collect { onEach(it) }
    }
  }

  private fun resolveYouTubeLocale(
    contentCountry: String?,
    contentLanguage: String?,
    appLanguage: String?,
    systemLocale: Locale,
  ): YouTubeLocale {
    val effectiveAppLocale =
      appLanguage?.takeUnless { it == SYSTEM_DEFAULT }?.let(Locale::forLanguageTag) ?: systemLocale

    val gl =
      contentCountry?.takeIf { it != SYSTEM_DEFAULT }
        ?: effectiveAppLocale.country.takeIf { it in CountryCodeToName }
        ?: systemLocale.country.takeIf { it in CountryCodeToName }
        ?: "US"

    val hl =
      contentLanguage?.takeIf { it != SYSTEM_DEFAULT }
        ?: effectiveAppLocale.toLanguageTag().takeIf { it in LanguageCodeToName }
        ?: effectiveAppLocale.language.takeIf { it in LanguageCodeToName }
        ?: "en"

    return YouTubeLocale(gl = gl, hl = hl)
  }

  override fun newImageLoader(context: PlatformContext): ImageLoader {
    val cacheSizeMb = imageCacheLimitMb ?: runBlocking { readImageCacheLimitMb() }
    return ImageLoader.Builder(this)
      .apply {
        crossfade(true)
        allowHardware(Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
        components {
          add(YouTubeThumbnailFallbackInterceptor(dataSaverProvider = { dataSaverEnabledCached }))
          add(LocalAlbumArtFetcher.Factory())
        }
        memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.25).build() }
        if (cacheSizeMb == 0) {
          diskCachePolicy(CachePolicy.DISABLED)
        } else {
          diskCache(
            DiskCache.Builder()
              .directory(cacheDir.resolve("coil"))
              .maxSizeBytes(cacheSizeMb * 1024 * 1024L)
              .build()
          )
        }
      }
      .build()
  }

  override fun onTrimMemory(level: Int) {
    super.onTrimMemory(level)
    if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN && isMainProcess() && !isCrashProcess()) {
      runCatching { SingletonImageLoader.get(this).memoryCache?.clear() }
    }
  }

  override fun onLowMemory() {
    super.onLowMemory()
    if (isMainProcess() && !isCrashProcess()) {
      runCatching { SingletonImageLoader.get(this).memoryCache?.clear() }
    }
  }

  private fun cleanupLegacyFilesDirCaches(rootFilesDir: File) {
    runCatching {
      File(rootFilesDir, "exoplayer").takeIf { it.exists() }?.deleteRecursively()
      File(rootFilesDir, "autoeq_index_cache.json").takeIf { it.isFile }?.delete()
      rootFilesDir.listFiles { file ->
        file.isFile && file.name.startsWith("canvas_v2_") && file.name.endsWith(".json")
      }?.forEach { it.delete() }
    }
  }

  private fun trimTransientCacheDir(rootCacheDir: File, purgeAllTransient: Boolean = false) {
    runCatching {
      val cutoffMs = System.currentTimeMillis() - TRANSIENT_CACHE_MAX_AGE_MS
      val transientDirs =
        listOf(
          "images",
          "cipher",
          "ejs_solver",
          "http_cache",
          "sonance_http_cache",
          "shared_videos",
          "canvas_cache",
        )
      transientDirs.forEach { name ->
        val dir = File(rootCacheDir, name)
        if (dir.exists() && dir.isDirectory) {
          dir.listFiles()?.forEach { child ->
            if (child.isFile && (purgeAllTransient || child.lastModified() in 1 until cutoffMs)) {
              child.delete()
            }
          }
        }
      }
      val tempPrefixes =
        listOf(
          "temp_ringtone_",
          "playlist_cover_crop_",
          "auto_backup_",
          "drive_backup_",
          "drive_restore_",
          "export_source_",
          "export_tagged_",
        )
      rootCacheDir.listFiles()?.forEach { file ->
        val isTransientTemp =
          file.name == "temp_restore.db" || tempPrefixes.any { file.name.startsWith(it) }
        if (
          file.isFile &&
            isTransientTemp &&
            (purgeAllTransient || file.lastModified() in 1 until cutoffMs)
        ) {
          file.delete()
        }
      }
    }
  }

  companion object {
    private const val TRANSIENT_CACHE_MAX_AGE_MS = 24L * 60L * 60L * 1000L

    @Volatile var imageCacheLimitMb: Int? = null
    @Volatile var dataSaverEnabledCached: Boolean = false

    private val _isAppInForeground = MutableStateFlow(false)
    val isAppInForeground: StateFlow<Boolean> = _isAppInForeground.asStateFlow()

    suspend fun forgetAccount(context: Context) {
      Timber.d("forgetAccount: Clearing account session and cookies")
      context.dataStore.edit { settings ->
        settings.remove(InnerTubeCookieKey)
        settings.remove(VisitorDataKey)
        settings.remove(DataSyncIdKey)
        settings.remove(InnerTubeAuthUserKey)
        settings.remove(AccountNameKey)
        settings.remove(AccountEmailKey)
        settings.remove(AccountChannelHandleKey)
      }

      YouTube.cookie = null
      YouTube.visitorData = null
      YouTube.dataSyncId = null
      YouTube.authUser = "0"
      InnerTubeXResolver.onSessionChanged()

      withContext(Dispatchers.Main) {
        android.webkit.CookieManager.getInstance().apply {
          removeAllCookies { removed ->
            Timber.d("forgetAccount: CookieManager cleared (removed=%s)", removed)
          }
          flush()
        }
      }
    }
  }
}
