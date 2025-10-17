package com.dubdev.ahln

import android.app.Application
import android.net.ConnectivityManager
import android.util.Log
import com.dubdev.ahln.utils.CrashHandler
import com.dubdev.ahln.utils.Keys
import com.dubdev.ahln.utils.PreferencesManager
import com.dubdev.ahln.utils.Utils
import com.github.anrwatchdog.ANRWatchDog
import com.google.firebase.crashlytics.FirebaseCrashlytics
import dagger.hilt.android.HiltAndroidApp
import io.paperdb.Paper


@HiltAndroidApp
class MyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        PreferencesManager.with(this)
        Paper.init(this)
        val macAddress = Utils.getMacAddress(ConnectivityManager.TYPE_WIFI)
        Log.d("TAG", "onCreate: macAddress : $macAddress")
        Thread.setDefaultUncaughtExceptionHandler(CrashHandler(this))
        ANRWatchDog().setANRListener { error ->
            // Detected freeze or UI block
            Log.e("ANR", "App is frozen!", error)
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            val instance = FirebaseCrashlytics.getInstance()
            instance.log("App is frozen on boxId : $boxId")
            instance.recordException(error)

            // Optionally: log, report, or restart app
        }.start()
    }


    companion object {


    }
}