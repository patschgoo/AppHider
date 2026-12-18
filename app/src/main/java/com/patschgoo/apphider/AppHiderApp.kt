package com.patschgoo.apphider

import android.app.Application
import com.patschgoo.apphider.data.AppRepository
import com.patschgoo.apphider.data.Prefs
import com.patschgoo.apphider.shizuku.ShizukuManager

class AppHiderApp : Application() {
    lateinit var prefs: Prefs
        private set
    lateinit var shizuku: ShizukuManager
        private set
    lateinit var repository: AppRepository
        private set

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        shizuku = ShizukuManager(this).also { it.start() }
        repository = AppRepository(this, shizuku, prefs)
    }
}
