package app.weatheroutfit

import android.app.Application
import app.weatheroutfit.core.AppContainer

class WeatherOutfitApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
