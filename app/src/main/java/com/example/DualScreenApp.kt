package com.example

import android.app.Application
import com.example.capture.AudioMeterManager
import com.example.data.DualScreenDatabase
import com.example.data.StudioPreferencesRepository
import com.example.data.StudioRepository
import com.example.input.InputPeripheralManager

class AppContainer(application: Application) {
    val database: DualScreenDatabase = DualScreenDatabase.getInstance(application)
    val studioRepository: StudioRepository = StudioRepository(application, database)
    val preferencesRepository: StudioPreferencesRepository = StudioPreferencesRepository(application)
    val audioMeterManager: AudioMeterManager = AudioMeterManager(application)
    val inputPeripheralManager: InputPeripheralManager = InputPeripheralManager(application)
}

class DualScreenApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
