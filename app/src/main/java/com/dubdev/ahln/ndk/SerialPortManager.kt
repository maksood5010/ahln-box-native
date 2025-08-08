package com.dubdev.ahln.ndk

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.lifecycle.lifecycleScope
import com.dubdev.ahln.android_serialport_api.SerialPortFinder
import com.dubdev.ahln.utils.GlobalManager
import com.dubdev.ahln.utils.Keys
import com.dubdev.ahln.utils.PreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SerialPortManager(
    private val context: Context,
    private val baudRate: String,
    private val hexCommand: String,
    private val checkInterval: Long = 500L,
    private val onValidPortFound: (String) -> Unit,
    private val onDataReceived: (Int) -> Unit
) {

    private var com: SerialControl? = null
    private var handler = Handler(Looper.getMainLooper())
    private var onDataCame = false
    private var statusInt: Int? = null

    val TAG  = javaClass.simpleName
    inner class SerialControl : SerialHelper() {
        override fun onDataReceived(ComRecData: ComBean) {
            val statusByte = ComRecData.bRec?.getOrNull(1) ?: return
            statusInt = statusByte.toInt() and 0xFF
            Log.d(TAG, "onDataReceived: statusByte $statusInt")
            onDataCame = true
            onDataReceived(statusInt!!)
            closeComPort(com)
        }
    }

    private val sendHexRunnable = object : Runnable {
        override fun run() {
            com?.sendHex(hexCommand)
            handler.postDelayed(this, checkInterval)
        }
    }

    private fun closeComPort(port: SerialHelper?) {
        Log.i(TAG, "closeComPort: ")
        handler.removeCallbacks(sendHexRunnable)
        port?.close()
    }


    private fun openComPort(ComPort: SerialHelper?) {
        CoroutineScope(Dispatchers.Default).launch {
            try {
                ComPort?.open()
                Log.i("TAG", "Serial Port Opened: ")
                handler.postDelayed(sendHexRunnable, 500)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    suspend fun startScanningPort() {
        val allPorts = SerialPortFinder().allDevicesPath
        for (it in allPorts) {
            Log.d(TAG, "initSerialPort: Checking port: $it")
            com = SerialControl().apply {
                setPort(it)
                setBaudRate(baudRate)
            }
            openComPort(com)
            delay(2000)
            if (onDataCame) {
                Log.d(TAG, "initSerialPort: found the port $it")
//                PreferencesManager.put(it, Keys.LOCKER_PORT)
                onValidPortFound(it)
                closeComPort(com)
                break
            }
            closeComPort(com)
        }
    }

    fun release() {
        closeComPort(com)
    }
}
