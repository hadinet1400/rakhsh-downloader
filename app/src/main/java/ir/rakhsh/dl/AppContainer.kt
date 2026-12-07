package ir.rakhsh.dl

import android.content.Context
import ir.rakhsh.dl.data.db.DownloadDao
import ir.rakhsh.dl.data.backup.BackupManager
import ir.rakhsh.dl.data.db.RakhshDatabase
import ir.rakhsh.dl.data.prefs.SettingsRepository
import ir.rakhsh.dl.engine.DownloadEngine
import ir.rakhsh.dl.engine.DownloadManager
import ir.rakhsh.dl.engine.HttpProbe
import ir.rakhsh.dl.engine.Notifier
import ir.rakhsh.dl.data.backup.WebDavBackup
import ir.rakhsh.dl.engine.dash.DashDownloader
import ir.rakhsh.dl.security.AppLockController
import ir.rakhsh.dl.engine.hls.HlsDownloader
import ir.rakhsh.dl.storage.StorageManager
import ir.rakhsh.dl.util.NetworkMonitor
import ir.rakhsh.dl.util.NetworkState
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient

/**
 * Small hand-wired dependency graph. No annotation processor, no reflection:
 * the whole object graph is three lazy fields deep.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    /** Application context for small helpers that need it outside a screen. */
    val context: Context get() = appContext

    val database: RakhshDatabase by lazy { RakhshDatabase.build(appContext) }
    val dao: DownloadDao by lazy { database.downloadDao() }
    val settings: SettingsRepository by lazy { SettingsRepository(appContext) }
    private val folderHolder = java.util.concurrent.atomic.AtomicReference("Rakhsh")
    private val categoryFoldersHolder = java.util.concurrent.atomic.AtomicBoolean(false)

    val storage: StorageManager by lazy {
        StorageManager(
            context = appContext,
            folderProvider = { folderHolder.get() },
            categoryFoldersProvider = { categoryFoldersHolder.get() },
        )
    }
    val notifier: Notifier by lazy { Notifier(appContext, lock.store) }

    /** PIN and fingerprint gate; read synchronously by the activity. */
    val lock: AppLockController by lazy { AppLockController(appContext) }
    val network: NetworkState by lazy { NetworkState(appContext) }

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
            .build()
    }

    val probe: HttpProbe by lazy { HttpProbe(client) }

    val engine: DownloadEngine by lazy {
        DownloadEngine(client, probe, storage)
    }

    val manager: DownloadManager by lazy {
        DownloadManager(
            appContext, dao, settings, engine, storage, notifier, network, probe,
            HlsDownloader(appContext, client),
            DashDownloader(appContext, client),
        )
    }

    val webDav: WebDavBackup by lazy { WebDavBackup(client) }

    val backup: BackupManager by lazy {
        BackupManager(appContext, settings, dao, manager, webDav)
    }

    /** Links handed over by share intents, consumed by the add sheet. */
    val shareInbox = MutableStateFlow<String?>(null)

    private val networkMonitor: NetworkMonitor by lazy {
        NetworkMonitor(appContext) { online -> manager.onNetworkChanged(online) }
    }

    private val scope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default,
    )

    init {
        networkMonitor.start()
        // Keep the storage folder in sync with whatever the user picked in settings.
        scope.launch {
            settings.settings.collect { current ->
                folderHolder.set(current.downloadFolder.ifBlank { "Rakhsh" })
                categoryFoldersHolder.set(current.categoryFolders)
            }
        }
    }
}
