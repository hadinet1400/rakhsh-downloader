package app.rakhsh.downloader

import android.app.Application
import app.rakhsh.downloader.engine.Notifier

class RakhshApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notifier.ensureChannels()
        container.manager.restore()
    }
}
