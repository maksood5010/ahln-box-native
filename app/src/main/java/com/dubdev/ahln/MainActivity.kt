package com.dubdev.ahln

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.Dialog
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
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Base64
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.graphics.scale
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.get
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.findFragment
import androidx.lifecycle.lifecycleScope
import com.dubdev.ahln.android_serialport_api.SerialPortFinder
import com.dubdev.ahln.databinding.ActivityMainBinding
import com.dubdev.ahln.databinding.CustomSnackbarBinding
import com.dubdev.ahln.databinding.DownloadDialogLayoutBinding
import com.dubdev.ahln.fragments.AdminFragment
import com.dubdev.ahln.fragments.BoxControlFragment
import com.dubdev.ahln.fragments.HomeFragment
import com.dubdev.ahln.fragments.SetupBoxFragment
import com.dubdev.ahln.ndk.ComBean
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
import com.google.firebase.crashlytics.FirebaseCrashlytics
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import net.ossrs.rtmp.ConnectCheckerRtmp
import org.eclipse.paho.client.mqttv3.IMqttActionListener
import org.eclipse.paho.client.mqttv3.IMqttToken
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import androidx.core.net.toUri
import com.dubdev.ahln.MainActivity.callback.publish
import com.dubdev.ahln.models.OtpListResponse
import com.dubdev.ahln.models.TrackingNumberMessage
import com.dubdev.ahln.video.ExoPlayerFrameExtractor
import dagger.hilt.android.UnstableApi
import io.paperdb.Paper

@AndroidEntryPoint
class MainActivity : AppCompatActivity(), MqttForegroundService.DataUpdateListener,
    ConnectCheckerRtmp, SurfaceHolder.Callback {
    private val viewModel: MainViewModel by viewModels()


    val extractor by lazy {
        ExoPlayerFrameExtractor(this, intervalMs = 100, binding.playerView)
    }

    //    val internetListener: InternetConnectionListener by lazy {
//        InternetConnectionListener(this)
//    }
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
    private var dimJob: Job? = null
    private val inactivityTimeout = 30_000L // 30 seconds

    private fun resetInactivityTimer() {
        brightenScreen()
        dimJob?.cancel()
        dimJob = lifecycleScope.launch {
            delay(inactivityTimeout)
            withContext(Dispatchers.Main) {
                dimScreen()
            }
        }
    }

    private fun brightenScreen() {
        val lp = window.attributes
        lp.screenBrightness = 1.0f
        window.attributes = lp
        Log.d("Brightness", "Screen brightened")
    }

    private fun dimScreen() {
        val lp = window.attributes
        lp.screenBrightness = 0.01f
        window.attributes = lp
        Log.d("Brightness", "Screen dimmed")
    }


    private fun requestPermission() {
        adbcommand("pm grant com.dubdev.ahln android.permission.CAMERA")
        adbcommand("appops set com.dubdev.ahln MANAGE_EXTERNAL_STORAGE allow")
        adbcommand("pm grant com.dubdev.ahln android.permission.WRITE_EXTERNAL_STORAGE")
        adbcommand("pm grant com.dubdev.ahln android.permission.RECORD_AUDIO")
        adbcommand("pm grant com.dubdev.ahln android.permission.READ_MEDIA_AUDIO")
        adbcommand("pm grant com.dubdev.ahln android.permission.READ_MEDIA_IMAGES")
        adbcommand("pm grant com.dubdev.ahln android.permission.READ_MEDIA_VIDEO")
        adbcommand("pm grant com.dubdev.ahln android.permission.POST_NOTIFICATIONS")

        if (!checkPermissionGranted()) {
            Log.d(TAG, "requestPermission: is Not Granted yet")
            requestPermissions(
                arrayOf<String>(
                    Manifest.permission.RECORD_AUDIO,
                    Manifest.permission.CAMERA,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ), 200
            )
        } else {
            Log.d(TAG, "requestPermission: is Granted ")
            initStreamCamera()
        }
    }

    private fun adbcommand(s: String) {
        KioskUtil.adbCommand(s)
    }

//    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
//        resetInactivityTimer()
//        return super.dispatchTouchEvent(ev)
//    }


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
            Log.d(TAG, "onAttach: is calling")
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
                Log.d(TAG, "onConnect: is called")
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
        var isLive: Boolean = false
        var isDelivery: Boolean = false
        var isDeliveryImageSent: Boolean = false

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
            isDeliveryImageSent = false
        }

        fun startProcessing(mainActivity: MainActivity) {
            CoroutineScope(Dispatchers.Default).launch {
                for (frame in frameChannel) {
                    val base64Frame = compressAndEncodeFrame(frame, width, height)
                    if (base64Frame != null) {
                        withContext(Dispatchers.IO) {
                            sendFrameToMqtt(base64Frame)
                            if (!isDeliveryImageSent && isDelivery) {
                                mainActivity.viewModel.sendThumbnail(base64Frame)
                                isDeliveryImageSent = true
                            }
                        }
                    } else {
                        Log.e("TAG", "compressAndEncodeFrame() returned null")
                    }
                }
            }
        }

        private fun sendFrameToMqtt(base64Frame: String) {
            if (isLive) {
                GlobalManager.activeLiveUserIds.forEach {
                    publish(Topics.getLiveStream(it), base64Frame)
                }
            } else if (isDelivery) {
                publish(Topics.deliveryStream, base64Frame)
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
        Log.d(TAG, "initStreamCamera: is called")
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
        val permissions =
            arrayOf(Manifest.permission.CAMERA, Manifest.permission.WRITE_EXTERNAL_STORAGE)
        return permissions.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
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


//        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
//            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
//            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
//            insets
//        }


        val boxID = PreferencesManager.get<String>(Keys.BOX_ID)
        Log.d(TAG, "onCreate: boxID $boxID")
//        val boxID:String? = null
        if (boxID == null || boxID == "") {
            replaceFragment(SetupBoxFragment(), false)
        } else {
            replaceFragment(HomeFragment(), false)
            initUI()
        }
        setObservers()
        if (!checkPermissionGranted()) {
            requestPermission()
        } else {
            initStreamCamera()
        }
    }

    override fun onBackPressed() {
        val currentFragment =
            supportFragmentManager.findFragmentById(R.id.fragmentContainerView)
        when (currentFragment) {
            is BoxControlFragment -> {
                Log.d(TAG, "handleOnBackPressed: Go directly to HomeFragment")
                supportFragmentManager.popBackStack(
                    null,
                    FragmentManager.POP_BACK_STACK_INCLUSIVE
                )
            }

            is AdminFragment -> {
                Log.d(TAG, "handleOnBackPressed: Go directly to HomeFragment")
                supportFragmentManager.popBackStack(
                    null,
                    FragmentManager.POP_BACK_STACK_INCLUSIVE
                )
            }

            else -> {
                // Let system handle default back
                Log.d(TAG, "handleOnBackPressed: Default")
                super.onBackPressed()
            }
        }
    }

    fun stopMyForegroundService() {
        Log.d(TAG, "stopMyForegroundService: ")
        MqttForegroundService.instance?.stopTimerTask()
    }

    private fun setObservers() {
        viewModel.otpListResponse.observe(this) {
            Log.d(TAG, "setObservers: otpListResponse")
            PreferencesManager.put(it, Keys.OFFLINE_OTP)
            Log.d(TAG, "setObservers: Offline OTPs saved successful")
        }
        viewModel.tabletResponse.observe(this) {
            Log.d(TAG, "onCreate:tabletResponse: $it ")
            if (it != null) {
                PreferencesManager.put(it.box_id, Keys.BOX_ID)
                Toast.success(this, "Success", "Tablet Registered Successfully")
                replaceFragment(HomeFragment(), false)
                initUI()
            } else {
                Toast.error(this, "Error", "Something Went Wrong")
            }
        }
        viewModel.checkTrackingNumResponse.observe(this) {
            Log.d(TAG, "onCreate:checkTrackingNumResponse: $it ")
            if (it.box_locker_string != null) {
                Toast.success(this, "Success", "Tracking Number Verified")
                openBoxFragment(it.box_locker_string.door, it.pin)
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
        viewModel.sentImageClick.observe(this) {
            Log.d(TAG, "setObservers: sentImageClick ")
            handleButtonClick()
        }
    }

    private fun onMessageArrived(topic: String, message: String) {
//        Log.d(TAG, "onMessageArrived: $topic $message")
//        Toast.info(this, topic, message)
        if (topic == Topics.updateAll) {
            downloadApkFile(message)
        } else if (topic == Topics.updateSingle) {
            downloadApkFile(message)
        }

    }

    private fun downloadApkFile(message: String) {


        viewModel.downloadFinishedLiveData.observe(this) { file ->
            dialogDownload?.dismiss()
            if (file != null) {
                installApk(file) // Your method to install APK
            } else {
                android.widget.Toast.makeText(
                    this,
                    "Download failed",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
        val apkFile = File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "update.apk")
        showProgressDialog()
        viewModel.downloadApk(message, apkFile)

    }

    private fun installApk(file: File) {
        Log.i(TAG, "installApk: path::${file.absolutePath}")
        KioskUtil.install(this, file)
//        MqttForegroundService.instance?.adbcommand("pm install -r ${file.absolutePath} && am start -n com.dubdev.ahln/.MainActivity")
    }

    fun showCustomSnackbar(message: String, success: Boolean = false) {
        val parent = findViewById<View>(android.R.id.content)
        val binding = CustomSnackbarBinding.inflate(layoutInflater)
        binding.snackbarText.text = message

        val color = if (success) R.color.success else R.color.error
        binding.root.setBackgroundColor(ContextCompat.getColor(this, color))

        val snackbar = Snackbar.make(parent, "", Snackbar.LENGTH_LONG)
        val snackbarView = snackbar.view
        snackbar.setDuration(3000)
        snackbarView.setBackgroundColor(Color.TRANSPARENT)
        snackbarView.setPadding(0, 0, 0, 0)
        snackbarView.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        (snackbarView as ViewGroup).addView(binding.root)
        snackbar.show()
    }


    @OptIn(UnstableApi::class)
    private fun initUI() {
        val clientID = PreferencesManager.get<String>(Keys.BOX_ID) ?: return
        FirebaseCrashlytics.getInstance().setUserId(clientID)
        mqttClient = MQTTClient(this, Constants.MQTT_URL, clientID)
        val serviceRunning = foregroundServiceRunning()
        Log.d(TAG, "onCreate: foregroundServiceRunning $serviceRunning")
        val serviceIntent = Intent(this, MqttForegroundService::class.java)
        if (!serviceRunning) {
            startService(serviceIntent)
            bindService(serviceIntent, serviceConnection, BIND_AUTO_CREATE)
        }
        lifecycleScope.launch {
            val port = PreferencesManager.get<String>(Keys.LOCKER_PORT)
            Log.d(TAG, "initUI: checking SerialPort with $port::${GlobalManager.port}")
            if (port==null) {
                initSerialPort()
            }
        }
        KioskUtil.setDeviceOwner(this@MainActivity)
        val numberOfLocker = PreferencesManager.get<Int>(Keys.NUMBER_OF_LOCKERS)
        Log.d(TAG, "initUI: numberOfLocker $numberOfLocker")
        if (numberOfLocker==null){
            viewModel.getBoxType()
        }

        val otp= PreferencesManager.get<OtpListResponse>(Keys.OFFLINE_OTP)
        if (otp==null){
            viewModel.createOtp()
        }
//        resetInactivityTimer()
//        internetListener.register()

    }

    private fun startLiveExternal() {
        extractor.startFrameExtraction(
            GlobalManager.rtspUrl,
            object : ExoPlayerFrameExtractor.ExoFrameCallback {
                override fun onFrameReady(frame: String?) {
                    if (!callback.isLive){
                        frame?.let {
                            GlobalManager.activeLiveUserIds.forEach {
                                publish(Topics.getLiveStream(it), frame)
                            }
                        }
                    }else{
                        extractor.stopFrameExtraction()
                    }
                }

                override fun onError(error: String) {
                    Log.e("MQTTStream", error)
                }

                override fun onPlayerReady() {
                    Log.d("MQTTStream", "Player ready!")
                }
            }
        )

    }


    var statusInt: Int? = null
    var onDataCame: Boolean = false

    inner class SerialControl : SerialHelper() {
        override fun onDataReceived(ComRecData: ComBean) {
            val statusByte = ComRecData.bRec?.get(1) ?: return
            statusInt = statusByte.toInt() and 0xFF
            onDataCame = true
            Log.d(TAG, "onDataReceived: ")
        }
    }

    var com: SerialControl? = null

    private val handler = Handler(Looper.getMainLooper())
    private val sendHexRunnable: Runnable = object : Runnable {
        override fun run() {
            com?.sendHex("f200ff2f") // Send your hex command
            handler.postDelayed(this, 250) // Repeat every 250 milli
        }
    }


    private fun closeComPort(ComPort: SerialHelper?) {

        handler.removeCallbacks(sendHexRunnable)
        if (ComPort != null) {
            ComPort.close()
        }

    }

    private fun openComPort(ComPort: SerialHelper?) {
        lifecycleScope.launch {
            try {
                ComPort?.open()
                Log.i("TAG", "Serial Port Opened: ")
                handler.postDelayed(sendHexRunnable, 500)
            } catch (e: Exception) {
                e.printStackTrace()
//                Toast.makeText(
//                    ,
//                    "Failed to open serial port: ${e.message}",
//                    Toast.LENGTH_SHORT
//                ).show()
            }
        }
    }

    private suspend fun initSerialPort() {
        val allPorts = SerialPortFinder().allDevicesPath
        for (it in allPorts) {
            Log.d(TAG, "initSerialPort: Checking port: $it")
            com = SerialControl().apply {
                setPort(it)
                setBaudRate(GlobalManager.baudRate)
            }
            openComPort(com)
            delay(3000)
            if (onDataCame) {
                Log.d(TAG, "initSerialPort: found the port $it")
                PreferencesManager.put(it, Keys.LOCKER_PORT)
                closeComPort(com)
                break
            }
            closeComPort(com)
        }
    }

//    fun startRepeatingTaskWithTimer() {
//        val allPorts = SerialPortFinder().allDevicesPath
//        var i=-1
//        val timer = Timer()
//        var prevCom: SerialControl? = null
//        timer.schedule(object : TimerTask() {
//            override fun run() {
//                Log.d(TAG, "run: timer.schedule every one second")
//                lifecycleScope.launch{
//                    try {
//                        i++
//                        Log.d(TAG, "run: checking  port : ${allPorts[i]}")
//                        if (i>=allPorts.size){
//                            Log.d(TAG, "run: no port found for serial")
//                            timer.cancel()
//                            return@launch
//                        }
//                        if (onDataCame){
//                            Log.d(TAG, "run: Found the serial Port  ${allPorts[i]}")
//                            timer.cancel()
//                            return@launch
//                        }
//                        if (prevCom!=null){
//                            Log.e(TAG, "run:prevCom close() ")
//                            prevCom?.close()
//                        }
//                        val com: SerialControl by lazy {
//                            SerialControl().apply {
//                                setPort(allPorts[i])
//                                setBaudRate(GlobalManager.baudRate)
//                            }
//                        }
//                        Log.d(TAG, "run: SerialControl init with ${allPorts[i]}")
//                        prevCom =com
//                        com.open()
//                        com.sendHex("f200ff2f")
//                        Log.i("TAG", "Serial Port Opened: ")
//                    } catch (e: Exception) {
//                        e.printStackTrace()
//                    }
//                }
//
//            }
//        }, 0, 1000) // Run every 1000 ms = 1 second
//    }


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

    fun openBoxFragment(door: String?, pin: String? = null) {
        if (BoxControlFragment.isRunning) {
            BoxControlFragment.updateDoor(door)
        } else {
            val boxControlFragment = BoxControlFragment().apply {
                arguments = Bundle().apply {
                    putString("door", door)
                    putString("pin", pin)
                }
            }
            replaceFragment(boxControlFragment, true)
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
        try {
            hideKeyboard()
            val transaction = supportFragmentManager.beginTransaction()
            Log.d(TAG, "replaceFragment: ${fragment.javaClass.simpleName}")
            if (back) {
                transaction.addToBackStack(fragment.javaClass.simpleName)
            }
            transaction.add(binding.fragmentContainerView.id, fragment)
            transaction.commit()
        } catch (e: IllegalStateException) {
            e.printStackTrace()
        }
    }

    fun hideKeyboard() {
        val inputMethodManager =
            getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as InputMethodManager
        val view = currentFocus ?: View(this)
        inputMethodManager.hideSoftInputFromWindow(view.windowToken, 0)
    }


    override fun mqttConnected(error: String?) {
        lifecycleScope.launch {
            withContext(Dispatchers.Main) {
                if (error == null) {
                    Toast.success(this@MainActivity, "Mqtt", "Mqtt Connection Successful")
                } else {
                    Toast.error(this@MainActivity, "Error", error)
                }
            }
        }
    }

    override fun closeAPP() {
//        finishAffinity()
    }

    override fun startLiveStream(isExternal: Boolean) {
        if (isExternal) {
            startLiveExternal()
            return
        }
        if (uvcCamera == null) {
//            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
//            val instance = FirebaseCrashlytics.getInstance()
//            instance.log("Camera Not Found On : $boxId")
//            instance.recordException(Exception("UVC Camera is null on box ID: $boxId"))
            Log.d(TAG, "startLiveStream: uvcCamera == null")
            initStreamCamera()
            return
        }
//        GlobalManager.activeLiveUserIds.forEach {
//            Log.d(TAG, "startLiveStream: on these userIds: ${Topics.getLiveStream(it)}")
//        }
        callback.isLive = true
        if (GlobalManager.activeLiveUserIds.isNotEmpty()) {
            rtmpUSB!!.startPreview(uvcCamera, width, height)
            uvcCamera?.setFrameCallback(callback, PIXEL_FORMAT_YUV420SP)
            callback.startProcessing(this@MainActivity)
        }
    }

    override fun stopLiveStream() {

        extractor.stopFrameExtraction()

        callback.isLive = false
        if (callback.isDelivery) return
        if (GlobalManager.activeLiveUserIds.isEmpty()) {
            Log.d(TAG, "stopLiveStream: ")
            rtmpUSB?.stopPreview(uvcCamera)
            callback.stopProcessing()
        }
    }

    override fun openBoxControl(door: String?) {
        openBoxFragment(door)
    }

    private val barcodeBuffer = StringBuilder()
    private var lastInputTime = 0L
    private val debounceDelay = 300L // milliseconds
    private var debounceHandler: Handler? = null
    private var debounceRunnable: Runnable = Runnable {
        val barcode = barcodeBuffer.toString()
        barcodeBuffer.clear()
        val serverStatus = getServerStatus() // Replace with your logic
        Log.d(TAG, "calling : handleScannedBarcode from debounceRunnable")
        handleScannedBarcode(barcode, serverStatus)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val focusedView = currentFocus
        if (focusedView is EditText) {
            return super.dispatchKeyEvent(event)
        }
        if (event.action == KeyEvent.ACTION_UP) {
            val unicode = event.unicodeChar
            val char = unicode.toChar()
            if (unicode > 0 && char != '\n') {
                Log.d(TAG, "dispatchKeyEvent: char $char")
                barcodeBuffer.append(char)
                debounceHandler?.removeCallbacks(debounceRunnable)
                debounceHandler = Handler(Looper.getMainLooper())
                debounceHandler?.postDelayed(debounceRunnable, debounceDelay)
                return super.dispatchKeyEvent(event)
            } else if (char == '\n') {
                debounceHandler?.removeCallbacks(debounceRunnable)
                val barcode = barcodeBuffer.toString()
                barcodeBuffer.clear()
                val serverStatus = getServerStatus()
                Log.d(TAG, "calling : handleScannedBarcode from dispatchKeyEvent")
                handleScannedBarcode(barcode, serverStatus)
                return super.dispatchKeyEvent(event)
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
        Log.d("Scanner", "Scanned: ${barcode.replace(Regex("[,;:=]"), "")}")
        val boxID = PreferencesManager.get<String>(Keys.BOX_ID) ?: return
//        resetInactivityTimer()
        if (viewModel.internetLiveData.value == true) {
            viewModel.checkTrackingNumber(
                TrackingNumberRequest(
                    barcode.replace(Regex("[,;:=]"), ""),
                    boxID
                )
            )
        }else{
            val list = Paper.book().read(Keys.TN_LIST, ArrayList())
                ?: ArrayList<TrackingNumberMessage>()
            val matchingModel = list.find { it.trackingNumber == barcode }
            if (matchingModel != null) {
                openBoxFragment(matchingModel.box_locker_string.door,matchingModel.otp)
                list.remove(matchingModel)
                Paper.book().write(Keys.TN_LIST, list)
            }else{
                showCustomSnackbar("Offline Tracking Number Is not valid",false)
            }
        }
        // Process scanned barcode
    }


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

    override fun onDestroy() {
        super.onDestroy()
//        internetListener.unregister()
        closeComPort(com)

    }

    private var deliveryStreamJob: Job? = null
    fun handleButtonClick() {
        if (!callback.isDelivery) {
            startDeliveryStream()
            deliveryStreamJob?.cancel()
            deliveryStreamJob = lifecycleScope.launch {
                delay(20_000)
                stopDeliveryStream()
            }
        }
    }

    private fun stopDeliveryStream() {
        Log.d(TAG, "stopPreview: from job")
        callback.isDelivery = false
        if (!callback.isLive) {
            rtmpUSB?.stopPreview(uvcCamera)
            callback.stopProcessing()
        }
    }

    private fun startDeliveryStream() {
        if (uvcCamera == null) {
            initStreamCamera()
            return
        }
        if (!callback.isLive) {
            callback.isDelivery = true
            rtmpUSB!!.startPreview(uvcCamera, width, height)
            uvcCamera?.setFrameCallback(callback, PIXEL_FORMAT_YUV420SP)
            callback.startProcessing(this@MainActivity)
        }
    }

    val bindView: DownloadDialogLayoutBinding by lazy {
        DownloadDialogLayoutBinding.inflate(
            layoutInflater
        )
    }

    private var dialogDownload: Dialog? = null


    private var isDialogShowing = false

    private fun setDialogDownload() {
        dialogDownload = Dialog(this)
        dialogDownload?.setContentView(bindView.root)
        dialogDownload?.setCancelable(false)
        dialogDownload?.window?.setFlags(
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        )

    }

    private fun showProgressDialog() {
        if (dialogDownload == null) setDialogDownload()

        if (dialogDownload != null && dialogDownload?.isShowing == false) {
            dialogDownload?.show()
        }
    }

}