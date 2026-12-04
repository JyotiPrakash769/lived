package app.lived

import android.app.Application
import app.lived.data.LivedRepository
import app.lived.system.Reminders
import app.lived.system.WeekendWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.maplibre.android.MapLibre

class LivedApplication : Application() {
    lateinit var repository: LivedRepository
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this)
        repository = LivedRepository(this)

        // Keep the home-screen widget in step with the app.
        scope.launch {
            repository.state.drop(1).debounce(300).collect { WeekendWidget.refresh(this@LivedApplication) }
        }
        // Arm or disarm the daily "on this day" check whenever the setting changes.
        scope.launch {
            repository.state.map { it.remindersEnabled }.distinctUntilChanged().collect { Reminders.sync(this@LivedApplication, it) }
        }
    }
}
