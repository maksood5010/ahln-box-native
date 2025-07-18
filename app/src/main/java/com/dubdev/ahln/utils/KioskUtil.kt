package com.dubdev.ahln.utils

import android.app.Activity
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

class KioskUtil {
    companion object {
        fun setDeviceOwner(context: Activity){
            //dpm set-device-owner com.dubdev.ahln/.utils.MyDeviceAdminReceiver
            adbCommand("dpm set-device-owner com.dubdev.ahln/.utils.MyDeviceAdminReceiver")
            startKioskMode(context)
        }
        fun removeDeviceOwner(context: Activity){
            //dpm remove-active-admin com.dubdev.ahln/.utils.MyDeviceAdminReceiver
            adbCommand("dpm remove-active-admin com.dubdev.ahln/.utils.MyDeviceAdminReceiver")
            stopKioskMode(context)
        }
        fun startKioskMode(context: Activity) {
            val devicePolicyManager =
                context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            val myDeviceAdmin = ComponentName(context, MyDeviceAdminReceiver::class.java)

//            if (devicePolicyManager.isAdminActive(myDeviceAdmin)) {
//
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

        fun installApkSilently(context: Context,file: File) {
            try {
                val devicePolicyManager = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
                val componentName = ComponentName(context, MyDeviceAdminReceiver::class.java)

                // Method 2: Using PackageInstaller for silent installation
                val packageInstaller = context.packageManager.packageInstaller
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)

                // Set silent installation flags
                params.setInstallReason(PackageManager.INSTALL_REASON_DEVICE_SETUP)

                val sessionId = packageInstaller.createSession(params)
                val session = packageInstaller.openSession(sessionId)

                // Copy APK to session
                val inputStream = FileInputStream(file)
                val outputStream = session.openWrite("package", 0, file.length())

                inputStream.use { input ->
                    outputStream.use { output ->
                        input.copyTo(output)
                    }
                }

                // Create intent for installation result
                val intent = Intent(context, InstallResultReceiver::class.java)
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    0,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                // Commit the session
                session.commit(pendingIntent.intentSender)
                session.close()

                Log.i(TAG, "APK installation initiated silently")

            } catch (e: Exception) {
                Log.e(TAG, "Silent installation failed: ${e.message}")
                e.printStackTrace()

                // Final fallback: Launch install intent
                launchInstallIntent(context,file)
            }
        }

        private fun launchInstallIntent(context: Context,file: File) {
            try {
                val apkUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )

                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(apkUri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }

                context.startActivity(intent)
                Log.i(TAG, "Launched install intent as fallback")

            } catch (e: Exception) {
                Log.e(TAG, "Failed to launch install intent: ${e.message}")
                e.printStackTrace()
            }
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