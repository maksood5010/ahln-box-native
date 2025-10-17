package com.dubdev.ahln.utils
import android.content.Context
import android.content.Intent
import android.util.Log
import com.dubdev.ahln.MainActivity
import com.dubdev.ahln.service.MqttForegroundService
import kotlin.system.exitProcess

class CrashHandler(private val context: Context) : Thread.UncaughtExceptionHandler {

    private val defaultExceptionHandler: Thread.UncaughtExceptionHandler? = Thread.getDefaultUncaughtExceptionHandler()

    override fun uncaughtException(t: Thread, e: Throwable) {
        // Log the crash for debugging purposes
        Log.d("APP", "uncaughtException: APP is crashed Reopening now")
        e.printStackTrace()

        // Create an Intent to relaunch your main activity
        try {
            val serviceIntent = Intent(context, MqttForegroundService::class.java)
            context.stopService(serviceIntent)
            Log.d("APP", "Foreground service stopped successfully")
        } catch (ex: Exception) {
            Log.e("APP", "Failed to stop service: ${ex.message}")
        }
        val launchIntent = context?.packageManager?.getLaunchIntentForPackage(context.packageName)
        launchIntent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context?.startActivity(launchIntent)

//        val intent = Intent(context, MainActivity::class.java).apply {
//            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
//        }
//        context.startActivity(intent)

        // Terminate the current process to ensure a clean restart
        exitProcess(2) // Or System.exit(2)
    }
}