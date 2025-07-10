package com.dubdev.ahln

import android.Manifest
import android.Manifest.permission
import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.YuvImage
import android.hardware.usb.UsbDevice
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Base64
import android.util.Log
import android.view.KeyEvent
import android.view.SurfaceHolder
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.graphics.scale
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.Fragment
import com.dubdev.ahln.databinding.ActivityMainBinding
import com.dubdev.ahln.databinding.CustomSnackbarBinding
import com.dubdev.ahln.fragments.HomeFragment
import com.dubdev.ahln.fragments.SetupBoxFragment
import com.dubdev.ahln.ndk.ComBean
import com.dubdev.ahln.ndk.DoorsManagerActivity
import com.dubdev.ahln.ndk.SerialHelper
import com.dubdev.ahln.request.TrackingNumberRequest
import com.dubdev.ahln.service.MqttForegroundService
import com.dubdev.ahln.usbcamUtils.RtmpUSB
import com.dubdev.ahln.utils.Constants
import com.dubdev.ahln.utils.GlobalManager
import com.dubdev.ahln.utils.GlobalManager.mqttClient
import com.dubdev.ahln.utils.Keys
import com.dubdev.ahln.utils.KioskUtil
import com.dubdev.ahln.utils.MQTTClient
import com.dubdev.ahln.utils.PreferencesManager
import com.dubdev.ahln.utils.Toast
import com.dubdev.ahln.utils.Topics
import com.dubdev.ahln.viewmodels.MainViewModel
import com.google.android.material.snackbar.Snackbar
import com.serenegiant.usb.IFrameCallback
import com.serenegiant.usb.USBMonitor
import com.serenegiant.usb.USBMonitor.OnDeviceConnectListener
import com.serenegiant.usb.USBMonitor.UsbControlBlock
import com.serenegiant.usb.UVCCamera
import com.serenegiant.usb.UVCCamera.PIXEL_FORMAT_YUV420SP
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import net.ossrs.rtmp.ConnectCheckerRtmp
import org.eclipse.paho.client.mqttv3.IMqttActionListener
import org.eclipse.paho.client.mqttv3.IMqttToken
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

@AndroidEntryPoint
class MainActivity : AppCompatActivity(), MqttForegroundService.DataUpdateListener, ConnectCheckerRtmp, SurfaceHolder.Callback {
    private val viewModel: MainViewModel by viewModels()

    val TAG = this.javaClass.simpleName
    var foregroundService: MqttForegroundService? = null


    private val binding: ActivityMainBinding by lazy {
        ActivityMainBinding.inflate(layoutInflater)
    }

    //, View.OnTouchListener
    private var usbMonitor: USBMonitor? = null
    private var uvcCamera: UVCCamera? = null
    private val width = 640
    private val height = 480
    private var rtmpUSB: RtmpUSB? = null
    private var isPreview: Boolean = false

    private fun requestPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            requestPermissions(
                arrayOf<String>(
                    Manifest.permission.RECORD_AUDIO,
                    Manifest.permission.CAMERA,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ), 200
            )
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 200) {
            if (grantResults.size > 0) {
                val writeStorage = grantResults[0] == PackageManager.PERMISSION_GRANTED
                if (grantResults.size > 1) {
                    val cameraAccepted = grantResults[1] == PackageManager.PERMISSION_GRANTED
                    if (writeStorage && cameraAccepted) {
                        initStreamCamera()
                    }
                }
            }
        }
    }

    var onDeviceConnectListener: OnDeviceConnectListener = object : OnDeviceConnectListener {
        override fun onAttach(device: UsbDevice?) {
            if (usbMonitor != null && device != null) {
                if (!usbMonitor!!.hasPermission(device)) usbMonitor!!.requestPermission(device)
                else {
                    try {
                        val ctrlBlock = usbMonitor!!.openDevice(device)
                        val camera = UVCCamera()
                        camera.open(ctrlBlock)
                        try {
                            camera.setPreviewSize(width, height, UVCCamera.FRAME_FORMAT_MJPEG)
                        } catch (e: IllegalArgumentException) {
                            camera.destroy()
                            try {
                                camera.setPreviewSize(width, height, UVCCamera.DEFAULT_PREVIEW_MODE)
                            } catch (e1: IllegalArgumentException) {
                                return
                            }
                        }
                        uvcCamera = camera
//                        rtmpUSB!!.startPreview(uvcCamera, width, height)
//                        uvcCamera?.setFrameCallback(callback, PIXEL_FORMAT_YUV420SP)
                        //UsbDevice device1 = uvcCamera.getDevice();
                    } catch (e: UnsupportedOperationException) {
                        e.printStackTrace()
                    } catch (e: java.lang.Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }

        override fun onDettach(device: UsbDevice) {
            if (uvcCamera != null) {
                uvcCamera!!.close()
                uvcCamera = null
            }
        }

        override fun onConnect(device: UsbDevice, ctrlBlock: UsbControlBlock, createNew: Boolean) {
            try {
                val camera = UVCCamera()
                camera.open(ctrlBlock)
                try {
                    camera.setPreviewSize(width, height, UVCCamera.FRAME_FORMAT_YUYV)
                } catch (e: IllegalArgumentException) {
                    camera.destroy()
                    try {
                        camera.setPreviewSize(width, height, UVCCamera.DEFAULT_PREVIEW_MODE)
                    } catch (e1: IllegalArgumentException) {
                        return
                    }
                }
                uvcCamera = camera
//                rtmpUSB!!.startPreview(uvcCamera, width, height)
                //UsbDevice device1 = uvcCamera.getDevice();
            } catch (e: java.lang.Exception) {
                e.printStackTrace()
            }
        }

        override fun onDisconnect(device: UsbDevice, ctrlBlock: UsbControlBlock) {
            if (uvcCamera != null) {
                uvcCamera!!.close()
                uvcCamera = null
            }
        }

        override fun onCancel(device: UsbDevice) {
        }
    }

    object callback : IFrameCallback {
        private val width = 640
        private val height = 480
        private var lastSentTime = 0L
        private val frameChannel = Channel<ByteBuffer>(capacity = 2)
        override fun onFrame(frame: ByteBuffer?) {
            val now = System.currentTimeMillis()
            if (now - lastSentTime >= 100) {
                lastSentTime = now
                if (frame != null) {
                    frameChannel.trySend(frame)
                }
            }

        }

        fun stopProcessing() {
            Log.d("TAG", "stopProcessing: ")
        }

        fun startProcessing() {
            CoroutineScope(Dispatchers.Default).launch {
                for (frame in frameChannel) {
                    val base64Frame = compressAndEncodeFrame(frame, width, height)
                    if (base64Frame != null) {
                        withContext(Dispatchers.IO) {
                            sendFrameToMqtt(base64Frame)
                        }
                    } else {
                        Log.e("TAG", "compressAndEncodeFrame() returned null")
                    }
                }
            }
        }

        private fun sendFrameToMqtt(base64Frame: String) {
            GlobalManager.activeLiveUserIds.forEach {
                publish(Topics.getLiveStream(it), base64Frame)
            }
        }

        fun publish(topic: String, message: String) {
            if (mqttClient?.isConnected() == true) {
                mqttClient?.publish(topic, message, 0, false, object : IMqttActionListener {
                    override fun onSuccess(asyncActionToken: IMqttToken?) {
                    }

                    override fun onFailure(
                        asyncActionToken: IMqttToken?, exception: Throwable?,
                    ) {
                        Log.d(this.javaClass.name, "Failed to publish message to topic")
                    }
                })
            } else {
                Log.d(this.javaClass.name, "Impossible to publish, no server connected")
            }
        }

        private fun compressAndEncodeFrame(frame: ByteBuffer, width: Int, height: Int): String? {
            return try {
                // Copy frame into a byte array
                val byteArray = ByteArray(frame.remaining())
                frame.rewind()
                frame.get(byteArray)

                // Create YUV image from NV21 data
                val yuvImage = YuvImage(byteArray, ImageFormat.NV21, width, height, null)
                val jpegStream = ByteArrayOutputStream()

                // Compress YUV to JPEG (low quality for small size)
                val quality = 40 // 0-100 (lower = smaller size)
                yuvImage.compressToJpeg(Rect(0, 0, width, height), quality, jpegStream)

                // Convert JPEG byte array to Bitmap (to allow scaling)
                val jpegBytes = jpegStream.toByteArray()
                val bitmap = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)

                // Scale down aggressively to reduce size
                val scaleFactor = 0.7f
                val scaledBitmap =
                    bitmap.scale((width * scaleFactor).toInt(), (height * scaleFactor).toInt())
                bitmap.recycle()

                // Recompress the scaled bitmap to JPEG again
                val finalStream = ByteArrayOutputStream()
                scaledBitmap.compress(Bitmap.CompressFormat.JPEG, quality, finalStream)
                scaledBitmap.recycle()

                val finalBytes = finalStream.toByteArray()
//                val sizeInKb = finalBytes.size / 1024.0
//                Log.d("BitmapSize", "Final compressed size: %.2f KB".format(sizeInKb))

                // Encode to Base64
                Base64.encodeToString(finalBytes, Base64.NO_WRAP)

            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }


    }


    private fun initStreamCamera() {

        try {
            rtmpUSB = RtmpUSB(binding.surfaceView, this)
            usbMonitor = USBMonitor(this, onDeviceConnectListener)
            binding.surfaceView.getHolder().addCallback(this)
            //openGlView.setOnTouchListener(this);
            rtmpUSB!!.enableAudio()

        } catch (e: java.lang.Exception) {
            Log.e("error =", e.toString())
        }
    }

    override fun onStart() {
        super.onStart()
        try {
            if (usbMonitor != null) usbMonitor?.register()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    var isServiceBound: Boolean = false
    private val serviceConnection: ServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(componentName: ComponentName, iBinder: IBinder) {
            Log.d(TAG, "onServiceConnected: foregroundService ")
            val binder: MqttForegroundService.LocalBinder =
                iBinder as MqttForegroundService.LocalBinder
            foregroundService = binder.getService()
            foregroundService?.setDataUpdateListener(this@MainActivity)
            isServiceBound = true
        }

        override fun onServiceDisconnected(componentName: ComponentName) {
            foregroundService = null
            isServiceBound = false
        }
    }


    fun checkPermissionGranted(): Boolean {
        val externalStoragePermission =
            ContextCompat.checkSelfPermission(this, permission.RECORD_AUDIO)
        val cameraPermission = ContextCompat.checkSelfPermission(this, permission.CAMERA)
        return externalStoragePermission == PackageManager.PERMISSION_GRANTED && cameraPermission == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("HardwareIds")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(binding.root)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        window.decorView.setOnApplyWindowInsetsListener { view, windowInsets ->
            windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
            view.onApplyWindowInsets(windowInsets)
        }

        if (!checkPermissionGranted()) {
            requestPermission()
        } else {
            initStreamCamera()
        }

//        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
//            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
//            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
//            insets
//        }

        KioskUtil.startKioskMode(this@MainActivity)

        val boxID = PreferencesManager.get<String>(Keys.BOX_ID)
//        val boxID:String? = null
        if (boxID == null) {
            replaceFragment(SetupBoxFragment(), false)
        } else {
            Log.d(TAG, "onCreate: boxID :: $boxID")
            replaceFragment(HomeFragment(), false)
            initService()

        }
        setObservers()
    }

    fun stopMyForegroundService() {
        Log.d(TAG, "stopMyForegroundService: ")
        GlobalManager.enableRelaunch = false
        KioskUtil.stopKioskMode(this)
    }

    private fun setObservers() {
        viewModel.tabletResponse.observe(this) {
            Log.d(TAG, "onCreate:tabletResponse: $it ")
            if (it != null) {
                PreferencesManager.put(it.box_id, Keys.BOX_ID)
                Toast.success(this, "Success", "Tablet Registered Successfully")
                replaceFragment(HomeFragment(), false)
                initService()
            } else {
                Toast.error(this, "Error", "Something Went Wrong")
            }
        }
        viewModel.checkTrackingNumResponse.observe(this) {
            Log.d(TAG, "onCreate:checkTrackingNumResponse: $it ")
            if (it.box_locker_string != null) {
                Toast.success(this, "Success", "Tracking Number Verified")
                openDoorsActivity(it.box_locker_string.door)
            } else {
                Toast.error(this, "Error", "Something Went Wrong")
            }
        }
        viewModel.onApiError.observe(this) {
            Log.d(TAG, "onCreate:onApiError: $it ")
            showCustomSnackbar("$it", false)
        }
        viewModel.mqttMessages.observe(this) { pair ->
//            Log.d("MainActivity", "Received MQTT topic: ${pair.first} Mqtt Message: ${pair.second}")
            onMessageArrived(pair.first, pair.second)
        }

    }

    private fun onMessageArrived(topic: String, message: String) {
//        Log.d(TAG, "onMessageArrived: $topic $message")
//        Toast.info(this, topic, message)

    }

    fun showCustomSnackbar(message: String, success: Boolean = false) {
        val parent = findViewById<View>(android.R.id.content)
        val binding = CustomSnackbarBinding.inflate(layoutInflater)
        binding.snackbarText.text = message

        val color = if (success) R.color.success else R.color.error
        binding.root.setBackgroundColor(ContextCompat.getColor(this, color))

        val snackbar = Snackbar.make(parent, "", Snackbar.LENGTH_LONG)
        val snackbarView = snackbar.view
        snackbar.setDuration(4000)
        snackbarView.setBackgroundColor(Color.TRANSPARENT)
        snackbarView.setPadding(0, 0, 0, 0)
        snackbarView.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        (snackbarView as ViewGroup).addView(binding.root)
        snackbar.show()
    }


    private fun initService() {
        val clientID = PreferencesManager.get<String>(Keys.BOX_ID) ?: return
        mqttClient = MQTTClient(this, Constants.MQTT_URL, clientID)
        val serviceRunning = foregroundServiceRunning()
        Log.d(TAG, "onCreate: foregroundServiceRunning $serviceRunning")
        val serviceIntent = Intent(this, MqttForegroundService::class.java)
        if (!serviceRunning) {
            startService(serviceIntent)
            bindService(serviceIntent, serviceConnection, BIND_AUTO_CREATE)
        }
        initSerialPort()
    }

    private fun initSerialPort() {
//        val serialPortPath= SerialPortFinder().allDevicesPath.reversed()
//        Log.d(TAG, "initSerialPort: ${serialPortPath.joinToString()}")
//        val allPorts = SerialPortFinder().allDevicesPath.reversed()
//        lifecycleScope.launch {
//            for (path in allPorts) {
//                val isWorking = checkSerialPort(path)
//                Log.d("SerialPort", "Path $path responded: $isWorking")
//
//                if (isWorking) {
//                    // Use the working path
//                    break
//                }
//            }
//        }
    }

    fun foregroundServiceRunning(): Boolean {
        val activityManager = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        for (service in activityManager.getRunningServices(Int.MAX_VALUE)) {
            Log.d(TAG, "foregroundServiceRunning: ${service.service.className}")
            if (MqttForegroundService::class.java.name == service.service.className) {
                return true
            }
        }
        return false
    }

    private val doorLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            Log.d(TAG, "doorLauncher: it.resultCode ${it.resultCode}")
            if (it.resultCode == Activity.RESULT_OK) {
                supportFragmentManager.popBackStack()
            }
        }

    fun openDoorsActivity(door: String?) {
        if (DoorsManagerActivity.isRunning) {
            DoorsManagerActivity.updateDoor(door)
        } else {
            val intent = Intent(this, DoorsManagerActivity::class.java)
            if (door != null) {
                intent.putExtra("door", door)
            }
            doorLauncher.launch(intent)
        }
    }


    /*
    val args = Bundle().apply {
        putString(argKey, argValue)
    }
    fragment.arguments = args
    val myValue = requireArguments().getString("argKey")
    */
    fun replaceFragment(fragment: Fragment, back: Boolean = true) {
        hideKeyboard()
        val transaction = supportFragmentManager.beginTransaction()
        Log.d(TAG, "replaceFragment: ${fragment.javaClass.simpleName}")
        if (back) {
            transaction.addToBackStack(fragment.javaClass.simpleName)
        }
        transaction.add(binding.fragmentContainerView.id, fragment)
        transaction.commit()
    }

    fun hideKeyboard() {
        val inputMethodManager =
            getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as InputMethodManager
        val view = currentFocus ?: View(this)
        inputMethodManager.hideSoftInputFromWindow(view.windowToken, 0)
    }

    override fun isConnected(isConnected: Boolean?) {
//        Log.i(TAG, "onDataUpdated: Checking Mqtt is isConnected : $isConnected")
    }

    override fun startLiveStream() {
        if (uvcCamera==null)return
        GlobalManager.activeLiveUserIds.forEach {
            Log.d(TAG, "startLiveStream: on these userIds: ${Topics.getLiveStream(it)}")
        }
        if (GlobalManager.activeLiveUserIds.isNotEmpty()) {
            isPreview = true
            rtmpUSB!!.startPreview(uvcCamera, width, height)
            uvcCamera?.setFrameCallback(callback, PIXEL_FORMAT_YUV420SP)
            callback.startProcessing()
        }
    }

    override fun stopLiveStream() {
        if (GlobalManager.activeLiveUserIds.isEmpty()) {
            Log.d(TAG, "stopLiveStream: ")
            isPreview = false
            rtmpUSB?.stopPreview(uvcCamera)
            callback.stopProcessing()
        } else {
            Log.d(
                TAG,
                "stopLiveStream: activeLiveUserIds not empty::: ${GlobalManager.activeLiveUserIds}"
            )
        }
    }

    private val barcodeBuffer = StringBuilder()
    private var lastInputTime = 0L
    private val debounceDelay = 300L // milliseconds
    private var debounceHandler: Handler? = null
    private var debounceRunnable: Runnable = Runnable {
        val barcode = barcodeBuffer.toString()
        barcodeBuffer.clear()
        val serverStatus = getServerStatus() // Replace with your logic
        handleScannedBarcode(barcode, serverStatus)
    }


    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_UP) {
            val char = keyCodeToChar(event.keyCode)
            if (char != null && char != '\n') {
                barcodeBuffer.append(char)

                debounceHandler?.removeCallbacks(debounceRunnable)
                debounceHandler = Handler(Looper.getMainLooper())
                debounceHandler?.postDelayed(debounceRunnable, debounceDelay)
                return true
            } else if (char == '\n') {
                debounceHandler?.removeCallbacks(debounceRunnable)
                val barcode = barcodeBuffer.toString()
                barcodeBuffer.clear()
                val serverStatus = getServerStatus()
                handleScannedBarcode(barcode, serverStatus)
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    // Example server status check (you can adapt this)
    private fun getServerStatus(): Boolean {
        // Example: read from ViewModel, preferences, etc.
        return true
    }

    private fun keyCodeToChar(keyCode: Int): Char? {
        return when {
            keyCode in 7..16 -> (keyCode + 41).toChar() // 0-9
            keyCode in 29..54 -> (keyCode + 68).toChar() // A-Z
            keyCode in 55..60 -> { // Special characters
                val specialChars = listOf(';', '=', ',', '-', '.', '*')
                specialChars.getOrNull(keyCode - 55)
            }

            keyCode == KeyEvent.KEYCODE_ENTER -> '\n'
            else -> null
        }
    }

    private fun handleScannedBarcode(barcode: String, serverStatus: Boolean) {
        Log.d("Scanner", "Scanned: $barcode")
        val boxID = PreferencesManager.get<String>(Keys.BOX_ID) ?: return
        viewModel.checkTrackingNumber(TrackingNumberRequest(barcode.replace(",", ""), boxID))
        // Process scanned barcode
    }


//    inner class SerialControl : SerialHelper() {
//        var tempListener: ((ComBean) -> Unit)? = null
//        override fun onDataReceived(ComRecData: ComBean) {
//            Log.d(TAG, "onDataReceived: is called ${ComRecData.bRec}")
//            tempListener?.invoke(ComRecData)
////            val statusByte = ComRecData.bRec?.get(1) ?: return
////            val statusInt = statusByte.toInt() and 0xFF
//        }
//    }

    suspend fun checkSerialPort(path: String): Boolean = withContext(Dispatchers.IO) {
        val result = CompletableDeferred<Boolean>()
        var tempCom: SerialHelper? = null

        try {
            val job = launch {
                tempCom = object : SerialHelper() {
                    override fun onDataReceived(ComRecData: ComBean) {
                        result.complete(true)
                        close()
                    }
                }.apply {
                    setPort(path)
                    setBaudRate("115200")
                    open()
                    sendHex("f200ff2f")
                }
            }

            // Timeout after 1000ms
            withTimeoutOrNull(1000) {
                result.await()
            } ?: false
        } catch (e: Exception) {
            false
        } finally {
            try {
                tempCom?.close()
            } catch (_: Exception) {
            }
        }
    }

    override fun onConnectionSuccessRtmp() {
        Log.d(TAG, "onConnectionSuccessRtmp: started")
    }


    override fun onConnectionFailedRtmp(reason: String?) {
        Log.d(TAG, "onConnectionFailedRtmp: $reason")
    }

    override fun onNewBitrateRtmp(bitrate: Long) {
        Log.d(TAG, "onNewBitrateRtmp: ")
    }

    override fun onDisconnectRtmp() {
        Log.d(TAG, "onDisconnectRtmp: ")
    }

    override fun onAuthErrorRtmp() {
        Log.d(TAG, "onAuthErrorRtmp:")
    }

    override fun onAuthSuccessRtmp() {
        Log.d(TAG, "onAuthSuccessRtmp: ")
    }

    override fun surfaceCreated(holder: SurfaceHolder) {

    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
    }


}