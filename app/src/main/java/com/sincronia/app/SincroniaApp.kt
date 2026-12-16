package com.sincronia.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

@HiltAndroidApp
class SincroniaApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var notifier: com.sincronia.app.alarm.AlarmNotifier

    @Inject
    lateinit var widgetRefresher: com.sincronia.app.widget.WidgetRefresher

    /** Lives as long as the process: work that follows the database, like the widget (Sprint 9). */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        notifier.createChannels()
        widgetRefresher.start(appScope)
    }

    // O inicializador padrão do WorkManager é removido no manifesto (seção 6.2),
    // então o WorkManager pega esta configuração e cria os workers pelo Hilt.
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()
}
