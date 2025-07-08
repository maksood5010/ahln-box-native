package com.dubdev.ahln

import android.app.Application
import com.dubdev.ahln.utils.PreferencesManager
import dagger.hilt.android.HiltAndroidApp


@HiltAndroidApp
class MyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        PreferencesManager.with(this)
    }


    companion object {


    }
}