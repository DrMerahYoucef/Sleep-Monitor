package com.example

import android.app.Application
import android.content.Context
import com.example.audio.AmbientSoundEngine
import com.example.audio.AudioClipPlayer
import com.example.data.db.SleepDatabase
import com.example.data.network.GeminiRepository
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.repository.SleepRepository
import com.example.service.SleepDndManager

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val database: SleepDatabase = SleepDatabase.getInstance(appContext)
    val sleepRepository: SleepRepository = SleepRepository(database.sleepDao())
    val prefsRepository: UserPreferencesRepository = UserPreferencesRepository(appContext)
    val geminiRepository: GeminiRepository = GeminiRepository()
    val ambientSoundEngine: AmbientSoundEngine = AmbientSoundEngine()
    val audioClipPlayer: AudioClipPlayer = AudioClipPlayer(appContext)
    val sleepDndManager: SleepDndManager = SleepDndManager(appContext, prefsRepository)
}

class SleepMonitorApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
