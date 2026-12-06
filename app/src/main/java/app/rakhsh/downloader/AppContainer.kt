package app.rakhsh.downloader

import android.content.Context
import app.rakhsh.downloader.data.db.DownloadDao
import app.rakhsh.downloader.data.db.RakhshDatabase
import app.rakhsh.downloader.data.prefs.SettingsRepository
import app.rakhsh.downloader.engine.DownloadEngine
import app.rakhsh.downloader.engine.DownloadManager
import app.rakhsh.downloader.engine.HttpProbe
import app.rakhsh.downloader.engine.Notifier
import app.rakhsh.downloader.storage.StorageManager
import app.rakhsh.downloader.util.NetworkMonitor
import app.rakhsh.downloader.util.NetworkState
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient

/**
 * Small hand-wired dependency graph. No annotation processor, no reflection:
 * the whole object graph is three lazy fields deep.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val database: RakhshDatabase by lazy { RakhshDatabase.build(appContext) }
    val dao: DownloadDao by lazy { database.downloadDao() }
    val settings: SettingsRepository by lazy { SettingsRepository(appContext) }
    val storage: StorageManager by lazy { StorageManager(appContext) }
    val notifier: Notifier by lazy { Notifier(appContext) }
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

    val engine: DownloadEngine by lazy {
        DownloadEngine(client, HttpProbe(client), storage)
    }

    val manager: DownloadManager by lazy {
        DownloadManager(appContext, dao, settings, engine, storage, notifier, network)
    }

    /** Links handed over by share intents, consumed by the add sheet. */
    val shareInbox = MutableStateFlow<String?>(null)

    private val networkMonitor: NetworkMonitor by lazy {
        NetworkMonitor(appContext) { online -> manager.onNetworkChanged(online) }
    }

    init {
        networkMonitor.start()
    }
}
