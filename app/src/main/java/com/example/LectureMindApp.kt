package com.example

import android.app.Application
import com.example.audio.LectureRecordingService

class LectureMindApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // NOTE: Firebase App Check is intentionally initialized in MainActivity.onCreate()
        // with the launch Intent (never here) so debug tokens are passed properly.
        LectureRecordingService.ensureNotificationChannel(this)
        container = AppContainer(this)
    }
}
