package com.dubdev.ahln.ndk

import android.util.Log
import com.dubdev.ahln.android_serialport_api.SerialPort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.InterruptedIOException
import java.io.OutputStream
import java.security.InvalidParameterException

/**
 * @author Maksood
 */

abstract class SerialHelper @JvmOverloads constructor(
    private var port: String = "/dev/s3c2410_serial0",
    private var baudRate: Int = 9600,
) {
    private var mSerialPort: SerialPort? = null
    private var mOutputStream: OutputStream? = null
    private var mInputStream: InputStream? = null

    private val serialScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var _bLoopData = byteArrayOf(0x30)
    private var iDelay = 500
    var isOpen: Boolean = false
        private set

    constructor(sPort: String, sBaudRate: String) : this(sPort, sBaudRate.toInt())

    suspend fun open() = withContext(Dispatchers.IO) {
        if (isOpen) return@withContext
        try {
            mSerialPort = SerialPort(File(port), baudRate, 0)
            mOutputStream = mSerialPort?.outputStream
            mInputStream = mSerialPort?.inputStream
            isOpen = true
            startReading()
            startSending()
        } catch (e: SecurityException) {
            throw e
        } catch (e: IOException) {
            throw e
        } catch (e: InvalidParameterException) {
            throw e
        }
    }

    fun close() {
        serialScope.cancel()
        try {
            mSerialPort?.close()
        } catch (_: Exception) {
        } finally {
            mSerialPort = null
            isOpen = false
        }
    }

    fun send(bOutArray: ByteArray?) {
        try {
            mOutputStream?.write(bOutArray)
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    fun sendHex(sHex: String) {
        if (sHex.lowercase() != "f200ff2f") {
            println("sendHex: now ::$sHex")
        }
        val bOutArray = MyFunc.HexToByteArr(sHex)
        send(bOutArray)
    }

    fun sendTxt(sTxt: String) {
        send(sTxt.toByteArray())
    }

    private fun startReading() {
        serialScope.launch {
            val packetBuffer = ByteArrayOutputStream()
            try {
                while (isActive && mInputStream != null) {
                    val buffer = ByteArray(512)
                    val size = mInputStream?.read(buffer) ?: break
                    if (size <= 0) continue

                    val actualData = buffer.copyOf(size)

                    if (actualData[0] == 0xF2.toByte() && packetBuffer.size() > 0) {
                        val comRecData =
                            ComBean(port, packetBuffer.toByteArray(), packetBuffer.size())
                        withContext(Dispatchers.Main) { onDataReceived(comRecData) }
                        packetBuffer.reset()
                    }

                    packetBuffer.write(actualData)


                    if (packetBuffer.size() > 2048) {
                        val comRecData =
                            ComBean(port, packetBuffer.toByteArray(), packetBuffer.size())
                        withContext(Dispatchers.Main) { onDataReceived(comRecData) }
                        packetBuffer.reset()
                    }else {
                        Log.d("TAG", "startReading: packetBuffer.size() < 2048 ")
                        val dataStr = String(actualData, Charsets.UTF_8)
                        if (isValidDataString(dataStr)) {
                            println("string:value:: $dataStr")
                            val comRecData =
                                ComBean(dataStr, packetBuffer.toByteArray(), packetBuffer.size())
                            onDataReceived(comRecData)
                        }

                    }


                    delay(50)
                }
            } catch (e: Exception) {
                if (e is InterruptedIOException) {
                    // Silent ignore or log once
                    Log.w("SerialHelper", "Port closed, read interrupted.")
                } else {
                    e.printStackTrace()
                }
            }
        }
    }
    fun isValidDataString(dataStr: String): Boolean {
        val trimmed = dataStr.trim()
        // pattern: one or more digits, optionally followed by comma+digits repeating
        return trimmed.matches(Regex("""\d+(,\d+)*"""))
    }

    private fun startSending() {
        serialScope.launch {
            while (isActive) {
                send(getbLoopData())
                delay(iDelay.toLong())
            }
        }
    }

    fun setBaudRate(iBaud: Int): Boolean {
        return if (isOpen) false else {
            baudRate = iBaud
            true
        }
    }

    fun setBaudRate(sBaud: String): Boolean = setBaudRate(sBaud.toInt())

    fun setPort(sPort: String): Boolean {
        return if (isOpen) false else {
            port = sPort
            true
        }
    }

    fun getbLoopData(): ByteArray = _bLoopData
    fun setbLoopData(bLoopData: ByteArray) {
        _bLoopData = bLoopData
    }

    fun setTxtLoopData(sTxt: String) {
        _bLoopData = sTxt.toByteArray()
    }

    fun setHexLoopData(sHex: String) {
        _bLoopData = MyFunc.HexToByteArr(sHex)
    }

    fun getiDelay(): Int = iDelay
    fun setiDelay(delay: Int) {
        iDelay = delay
    }

    protected abstract fun onDataReceived(ComRecData: ComBean)
}
