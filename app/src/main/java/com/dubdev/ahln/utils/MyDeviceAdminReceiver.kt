package com.dubdev.ahln.utils

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

class MyDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
//dpm set-device-owner com.dubdev.ahln/.utils.MyDeviceAdminReceiver
//adb shell dpm remove-active-admin com.dubdev.ahln/.utils.MyDeviceAdminReceiver

        super.onEnabled(context, intent)
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
    }

}