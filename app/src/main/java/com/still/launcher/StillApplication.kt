package com.still.launcher

import android.app.Application
import com.still.launcher.data.AppRepository
import com.still.launcher.data.MediaRepository
import com.still.launcher.data.PreferencesStore
import com.still.launcher.data.UsageStatsRepository

class StillApplication : Application() {

    lateinit var preferencesStore: PreferencesStore
        private set

    lateinit var appRepository: AppRepository
        private set

    lateinit var usageStatsRepository: UsageStatsRepository
        private set

    lateinit var mediaRepository: MediaRepository
        private set

    override fun onCreate() {
        super.onCreate()
        preferencesStore = PreferencesStore(this)
        appRepository = AppRepository(this)
        usageStatsRepository = UsageStatsRepository(this)
        mediaRepository = MediaRepository(this)
    }
}
