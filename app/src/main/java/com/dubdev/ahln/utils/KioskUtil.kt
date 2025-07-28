package com.dubdev.ahln.utils

import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.UserManager
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.dubdev.ahln.MainActivity
import com.dubdev.ahln.ota.InstallResultReceiver
import java.io.BufferedReader
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import kotlin.system.exitProcess

class KioskUtil {
    companion object {
        fun setDeviceOwner(context: Activity){
            //dpm set-device-owner com.dubdev.ahln/.utils.MyDeviceAdminReceiver
            adbCommand("dpm set-device-owner com.dubdev.ahln/.utils.MyDeviceAdminReceiver")
            startKioskMode(context)
        }
        fun removeDeviceOwner(context: Activity){
            //dpm remove-active-admin com.dubdev.ahln/.utils.MyDeviceAdminReceiver
//            adbCommand("dpm remove-active-admin com.dubdev.ahln/.utils.MyDeviceAdminReceiver")
            Log.d(TAG, "removeDeviceOwner: context: Activity")
            val devicePolicyManager =
                context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            val myDeviceAdmin = ComponentName(context, MyDeviceAdminReceiver::class.java)
            if (devicePolicyManager.isDeviceOwnerApp(context.packageName)){
                devicePolicyManager.clearDeviceOwnerApp(context.packageName)
            }
            stopKioskMode(context)
        }
        fun removeDeviceOwner(context: Context){
            Log.d(TAG, "removeDeviceOwner: context: Context")
            val devicePolicyManager =
                context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            if (devicePolicyManager.isDeviceOwnerApp(context.packageName)){
                devicePolicyManager.clearDeviceOwnerApp(context.packageName)
            }
        }
        fun startKioskMode(context: Activity) {
            val devicePolicyManager =
                context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            val myDeviceAdmin = ComponentName(context, MyDeviceAdminReceiver::class.java)

//            if (devicePolicyManager.isAdminActive(myDeviceAdmin)) {
//                Log.d("TAG", "startKioskMode: context.startLockTask")
//                context.startLockTask()
//            } else {
//                Log.d("TAG", "startKioskMode: devicePolicyManager.is Admin Not Active")
//                try {
//                    context.startActivity(
//                        Intent().setComponent(
//                            ComponentName(
//                                "com.android.settings",
//                                "com.android.settings.DeviceAdminSettings"
//                            )
//                        )
//                    )
//                } catch (e: ActivityNotFoundException) {
//                    Log.e("TAG", "startKioskMode: ActivityNotFoundException No Device")
//                }
//            }
            if (devicePolicyManager.isDeviceOwnerApp(context.packageName)) {
                val filter = IntentFilter(Intent.ACTION_MAIN)
                filter.addCategory(Intent.CATEGORY_HOME)
                filter.addCategory(Intent.CATEGORY_DEFAULT)
                val activity = ComponentName(context, MainActivity::class.java)
                devicePolicyManager.addPersistentPreferredActivity(myDeviceAdmin, filter, activity)
                val appsWhiteList = arrayOf("com.dubdev.ahln")
                devicePolicyManager.setLockTaskPackages(myDeviceAdmin, appsWhiteList)

                devicePolicyManager.addUserRestriction(
                    myDeviceAdmin, UserManager.DISALLOW_UNINSTALL_APPS
                )

            } else {
//                Toast.info(context,"Info","This App is not an Owner device")
                Log.d("TAG", "startKioskMode: This App is not an Owner device")
            }
        }

        fun stopKioskMode(context: Activity) {
            val devicePolicyManager =
                context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            val myDeviceAdmin = ComponentName(context, MyDeviceAdminReceiver::class.java)
            if (devicePolicyManager.isAdminActive(myDeviceAdmin)) {
                context.stopLockTask()
            }
            if (devicePolicyManager.isDeviceOwnerApp(context.packageName)) {
                devicePolicyManager.clearUserRestriction(
                    myDeviceAdmin, UserManager.DISALLOW_UNINSTALL_APPS
                )
            }
        }
        val TAG = this.javaClass.simpleName
        fun install(context: Context, apkFile: File) {
            val packageInstaller = context.packageManager.packageInstaller

            val inputStream = FileInputStream(apkFile)
            val packageName = context.packageName

            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            val sessionId = packageInstaller.createSession(params)
            val session = packageInstaller.openSession(sessionId)

            val out = session.openWrite("app_install", 0, apkFile.length())
            inputStream.copyTo(out)
            session.fsync(out)
            out.close()
            inputStream.close()

            val intent = Intent(context, InstallResultReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                1,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )

            session.commit(pendingIntent.intentSender)
            session.close()
        }
        fun installAPK(context: Context,file: File){
            try {
                val devicePolicyManager = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
                val componentName = ComponentName(context, MyDeviceAdminReceiver::class.java)
                val apkUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )

                // This method works for system updates and some device owner scenarios
                val inputStream = context.contentResolver.openInputStream(file.toUri())
                inputStream?.use { stream ->
                    devicePolicyManager.installSystemUpdate(
                        componentName,
                        apkUri,
                        ContextCompat.getMainExecutor(context),
                        object : DevicePolicyManager.InstallSystemUpdateCallback() {
                            override fun onInstallUpdateError(errorCode: Int, errorMessage: String) {
                                Log.e(TAG, "Install failed: $errorCode - $errorMessage")
                            }
                        }
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "installSystemUpdate failed: ${e.message}")
                // Fallback to silent install method
//                installApkSilently(context,file)
            }
        }
        fun restartApp(context: Context) {
            val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            intent?.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)

            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            alarmManager.set(
                AlarmManager.RTC,
                System.currentTimeMillis() + 100,
                pendingIntent
            )

            exitProcess(0)
        }
        fun adbCommand(command: String): String? {
            Log.d(TAG, "adbCommand: $command")
            var process: Process? = null
            var os: DataOutputStream? = null
            var excresult = ""
            try {
                process = Runtime.getRuntime().exec("su")
                os = DataOutputStream(process.outputStream)
                os.writeBytes(
                    """
                $command

                """.trimIndent()
                )
                os.writeBytes("exit\n")
                os.flush()
                val `in` = BufferedReader(InputStreamReader(process.inputStream))
                val stringBuffer = StringBuffer()
                var line: String? = null
                while (`in`.readLine().also { line = it } != null) {
                    stringBuffer.append("$line ")
                }
                excresult = stringBuffer.toString()
                Log.d("Maksood ADB Commands", excresult)
                os.close()
                // System.out.println(excresult);
            } catch (e: Exception) {
                e.printStackTrace()
            }
            return excresult
        }

    }


}