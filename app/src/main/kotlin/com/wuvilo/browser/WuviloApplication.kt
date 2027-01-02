package com.wuvilo.browser

import android.app.Application

class WuviloApplication : Application() {
    lateinit var container: WuviloContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = WuviloContainer(this)
    }
}
