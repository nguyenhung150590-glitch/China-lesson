package com.hskflashcard

import android.app.Application
import com.hskflashcard.di.AppContainer
import com.hskflashcard.di.DefaultAppContainer

class HskFlashcardApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
    }
}
