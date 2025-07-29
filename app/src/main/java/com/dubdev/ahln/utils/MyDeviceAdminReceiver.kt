package com.dubdev.ahln.utils

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

class MyDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        //pm install -r /storage/emulated/0/Android/data/com.dubdev.ahln/files/Download/update.apk && am start -n com.dubdev.ahln/.MainActivity
//        android.widget.Toast.makeText(context, "Device Admin Enabled", android.widget.Toast.LENGTH_SHORT).show()
        super.onEnabled(context, intent)
    }

    override fun onDisabled(context: Context, intent: Intent) {
        android.widget.Toast.makeText(context, "Device Admin Disabled", android.widget.Toast.LENGTH_SHORT).show()
        super.onDisabled(context, intent)
    }


}