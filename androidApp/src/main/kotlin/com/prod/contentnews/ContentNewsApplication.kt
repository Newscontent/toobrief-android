package com.prod.contentnews

import android.app.Application

class ContentNewsApplication : Application() {
    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        appContainer = AppContainer.getInstance(this)
    }

    companion object {
        fun from(context: android.content.Context): ContentNewsApplication =
            context.applicationContext as ContentNewsApplication
    }
}
