package com.dubdev.ahln.ota

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.util.Log

class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)) {
            PackageInstaller.STATUS_SUCCESS -> {
                Log.i("InstalledResult", "Installation success")
                Log.i("InstalledResult", "launchIntent::1")
                val launchIntent = context.packageManager.getLaunchIntentForPackage("com.dubdev.ahln")
                launchIntent?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(this)
                }
                Log.i("InstalledResult", "launchIntent::2")
                // Handle successful installation
            }
            PackageInstaller.STATUS_FAILURE -> {
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                Log.e("InstalledResult", "Installation failed: $message")
                // Handle installation failure
            }
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                Log.i("InstalledResult", "Installation pending user action")
                // This shouldn't happen in device owner mode, but handle if needed
            }
        }
    }
}
