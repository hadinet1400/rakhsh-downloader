package ir.rakhsh.dl

import android.app.Application
import ir.rakhsh.dl.engine.Notifier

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
