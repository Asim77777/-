package com.avshishi.app

import android.app.Application

class AvshishiApp : Application() {
    @Volatile private var instance: AppContainer? = null

    fun container(): AppContainer = instance ?: synchronized(this) {
        instance ?: AppContainer(this).also { instance = it }
    }

    override fun onCreate() {
        super.onCreate()
        container()
    }
}
