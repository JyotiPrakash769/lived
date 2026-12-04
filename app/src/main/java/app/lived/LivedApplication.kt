package app.lived

import android.app.Application
import app.lived.data.LivedRepository
import org.maplibre.android.MapLibre

class LivedApplication : Application() {
    lateinit var repository: LivedRepository
        private set

    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this)
        repository = LivedRepository(this)
    }
}
