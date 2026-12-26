package com.karuhundeveloper.cameratranslate

import android.app.Application
import com.karuhundeveloper.cameratranslate.core.AppState
import com.karuhundeveloper.cameratranslate.core.Prefs

class CameraTranslateApp : Application() {
    lateinit var prefs: Prefs
        private set

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        AppState.hydrate(prefs)
    }
}
