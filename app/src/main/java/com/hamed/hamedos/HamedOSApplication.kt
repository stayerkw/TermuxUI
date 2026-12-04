package com.hamed.hamedos

import android.app.Application

class HamedOSApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // Test builds: allow inspecting the terminal/desktop pages from a computer.
        if (BuildConfig.DEBUG) android.webkit.WebView.setWebContentsDebuggingEnabled(true)
        container = AppContainer(this)
    }
}
