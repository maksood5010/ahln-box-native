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
import android.view.Window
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
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.lifecycleScope
import com.dubdev.ahln.databinding.ActivityMainBinding
import com.dubdev.ahln.databinding.CustomSnackbarBinding
import com.dubdev.ahln.databinding.DownloadDialogLayoutBinding
import com.dubdev.ahln.fragments.AdminFragment
import com.dubdev.ahln.fragments.BoxControlFragment
import com.dubdev.ahln.fragments.HomeFragment
import com.dubdev.ahln.fragments.SetupBoxFragment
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
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.ossrs.rtmp.ConnectCheckerRtmp
import org.eclipse.paho.client.mqttv3.IMqttActionListener
import org.eclipse.paho.client.mqttv3.IMqttToken
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import com.dubdev.ahln.MainActivity.callback.publish
import com.dubdev.ahln.models.OtpListResponse
import com.dubdev.ahln.models.TrackingNumberMessage
import com.dubdev.ahln.ndk.SerialPortManager
import com.dubdev.ahln.ndk.WeightPortManager
import com.dubdev.ahln.service.InactivityHandler
import com.dubdev.ahln.utils.Utils
import com.dubdev.ahln.video.ExoPlayerFrameExtractor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.jiangdg.usb.USBMonitor
import com.jiangdg.usb.USBMonitor.*
import com.jiangdg.uvc.IFrameCallback
import com.jiangdg.uvc.UVCCamera
import com.jiangdg.uvc.UVCCamera.PIXEL_FORMAT_YUV420SP
import dagger.hilt.android.UnstableApi
import io.paperdb.Paper
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.isActive
import okio.Buffer
import kotlin.math.min

@AndroidEntryPoint
class MainActivity : AppCompatActivity(), MqttForegroundService.DataUpdateListener,
    ConnectCheckerRtmp, SurfaceHolder.Callback {

    private val viewModel: MainViewModel by viewModels()
    val inactivityHandler: InactivityHandler by lazy {
        InactivityHandler(this, onSHowDialog = {
            try{
                if (!isDestroyed) {
                    Log.d(TAG, "going back to Home: from inactivity")
                    supportFragmentManager.popBackStack(
                        null,
                        FragmentManager.POP_BACK_STACK_INCLUSIVE
                    )
                }
            }catch (e:IllegalStateException){
                e.printStackTrace()
            }
        })
    }
    var isFaceDetected= true
    var isFaceDetectionEnable: Boolean = true
    val extractor by lazy {
        ExoPlayerFrameExtractor(this, intervalMs = 100, binding.playerView)
    }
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
    private lateinit var lockerPortManager: SerialPortManager
    private lateinit var weightPortManager: WeightPortManager

    var surfaceAvailable= false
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

    var onDeviceConnectListener: OnDeviceConnectListener = object :
        OnDeviceConnectListener {
        override fun onAttach(device: UsbDevice) {
            Log.d(TAG, "onAttach: is calling")
            if (usbMonitor != null && device != null) {
                if (!usbMonitor!!.hasPermission(device)) usbMonitor!!.requestPermission(device)
                else {
                    try {
                        if (rtmpUSB?.isOnPreview==true)return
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
                        Log.d(TAG, "onAttach: set uvcCamera from onAttach")
                        if (uvcCamera!=null){
                            uvcCamera?.destroy()
                        }
                        uvcCamera = camera
                        rtmpUSB!!.startPreview(uvcCamera, width, height)
                        callback.setActivity(this@MainActivity)
                        uvcCamera?.setFrameCallback(callback, PIXEL_FORMAT_YUV420SP)
                    } catch (e: UnsupportedOperationException) {
                        e.printStackTrace()
                    } catch (e: java.lang.Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }

        override fun onDetach(device: UsbDevice?) {
            isFaceDetected=true
            rtmpUSB?.stopPreview(uvcCamera)
            if (uvcCamera != null) {
                uvcCamera?.setFrameCallback(null,0)
                uvcCamera?.destroy()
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
                if (uvcCamera!=null){
                    uvcCamera?.destroy()
                }
                Log.d(TAG, "onConnect: set uvcCamera from onConnect")
                uvcCamera = camera
                rtmpUSB!!.startPreview(uvcCamera, width, height)
                callback.setActivity(this@MainActivity)
                uvcCamera?.setFrameCallback(callback, PIXEL_FORMAT_YUV420SP)
            } catch (e: java.lang.Exception) {
                e.printStackTrace()
            }
        }

        override fun onDisconnect(device: UsbDevice, ctrlBlock: UsbControlBlock) {
            if (uvcCamera != null) {
                uvcCamera!!.destroy()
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
        private var lastFaceDetectionTime = 0L
        private var faceDetectionCooldownUntil = 0L
        private val frameChannel = Channel<ByteBuffer>(capacity = 2, onBufferOverflow = BufferOverflow.DROP_OLDEST)
        var isLive: Boolean = false
        var isDelivery: Boolean = false
        var isDeliveryImageSent: Boolean = false
        var isThumbnailSent: Boolean = false

        private var liveStreamJob: Job? = null
        var activityMain: MainActivity? = null
        fun setActivity(mainActivity: MainActivity){
            activityMain=mainActivity
        }

        private val faceDetector by lazy {
            val options = FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
                .build()
            FaceDetection.getClient(options)
        }

        override fun onFrame(frame: ByteBuffer?) {
            if (activityMain?.surfaceAvailable==false)return;
            val now = System.currentTimeMillis()
            if (isLive || isDelivery || !isThumbnailSent) {
                if (now - lastSentTime >= 100) {
                    lastSentTime = now
                    if (frame != null) {
                        frameChannel.trySend(frame)
                    }
                }
            }
            if (activityMain?.isFaceDetectionEnable==true){
                if (isLive || isDelivery) {
                    activityMain?.isFaceDetected = true
                    return
                }
                if (frame != null) {
                    if (now < faceDetectionCooldownUntil) return
                    if (now - lastFaceDetectionTime >= 1000) {
                        lastFaceDetectionTime = now
                        val copy = ByteBuffer.allocate(frame.remaining())
                        copy.put(frame.duplicate())
                        copy.flip()
                        detectFace(copy)
                    }
                }else{
                    Log.i("CallBack", "onFrame: is stopped")
                }
            }

        }
        private fun detectFace(frame: ByteBuffer) {
            val image = byteBufferToInputImage(frame, width, height)
            faceDetector.process(image)
                .addOnSuccessListener { faces ->
                    if (faces.isNotEmpty()) {
                        Log.d("FaceDetection", "Detected ${faces.size} face(s)")
                        Log.d("TAG", "detectFace: time taken ${System.currentTimeMillis() - lastFaceDetectionTime} ms")
                        activityMain?.inactivityHandler?.resetTimer()
                        activityMain?.isFaceDetected = true
                        faceDetectionCooldownUntil= System.currentTimeMillis() + 10_000
                    } else {
                        activityMain?.isFaceDetected = false
                    }
                }
                .addOnFailureListener { e ->
                    Log.e("FaceDetection", "Face detection failed: ${e.message}")
                }
        }
        private fun byteBufferToInputImage(buffer: ByteBuffer, width: Int, height: Int): InputImage {
            val data = ByteArray(buffer.remaining())
            buffer.get(data)
            buffer.rewind() // So frameChannel can still use the data

            // rotation = 0 because USB camera is usually upright; adjust if needed
            return InputImage.fromByteArray(
                data,
                width,
                height,
                0, // rotationDegrees
                InputImage.IMAGE_FORMAT_NV21
            )
        }


        fun stopProcessing() {
            isDeliveryImageSent = false
            liveStreamJob?.cancel()
            Log.d("TAG", "stopProcessing: liveStreamJob is cancelled")
        }

        fun startProcessing() {
            Log.i("Callback", "startProcessing: lastFaceDetectionTime :${lastFaceDetectionTime}")
            liveStreamJob = CoroutineScope(Dispatchers.IO).launch {
                var isFirstFrame = true
                for (frame in frameChannel) {
                    if (isFirstFrame) {
                        Log.i("Callback", "startProcessing: FirstFrame")
                        isFirstFrame = false
                        continue
                    }
                    if (isActive) {
                        try{
                            if (isLive||isDelivery){
                                val safeCopy = ByteBuffer.allocate(frame.remaining())
                                safeCopy.put(frame.duplicate())
                                safeCopy.flip()
                                val base64Frame = compressAndEncodeFrame(safeCopy, width, height)
                                if (base64Frame != null) {
                                    sendFrameToMqtt(base64Frame)
                                    if (!isDeliveryImageSent && isDelivery) {
                                        activityMain?.viewModel?.sendThumbnail(base64Frame)
                                        isDeliveryImageSent = true
                                    }
                                } else {
                                    Log.e("TAG", "compressAndEncodeFrame() returned null")
                                }
                            }
                        }catch (t: Throwable){
                            t.printStackTrace()
                        }
                    }
                }
            }
        }

        suspend fun sendThumbnailToMqtt(liveStreamImage: String): Boolean {
            Log.d("TAG", "sendThumbnail: 3")
            if (isThumbnailSent) return true

            val frame = frameChannel.receive()
            Log.d("TAG", "sendThumbnail: 4 ")
            val base64Frame = compressAndEncodeFrame(frame, width, height)
            if (base64Frame != null) {
                Log.d("TAG", "sendThumbnail: 5 ")
                withContext(Dispatchers.IO) {
                    publish(liveStreamImage, base64Frame)
                    Log.d("TAG", "sendThumbnail: 6 ")
                    isThumbnailSent = true
                }
                delay(2000)
                return isThumbnailSent
            }
            return false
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
        try {
            binding.surfaceView.holder.addCallback(this)
            Log.d(TAG, "initStreamCamera: is called:: ")
            rtmpUSB = RtmpUSB(binding.surfaceView, this)
            usbMonitor = USBMonitor(this, onDeviceConnectListener)
            //openGlView.setOnTouchListener(this);
            rtmpUSB!!.disableAudio()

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

        val serviceIntent = Intent(this, MqttForegroundService::class.java)
        bindService(serviceIntent, serviceConnection, BIND_IMPORTANT)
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
            Log.e(TAG, "foreground Service Disconnected: ")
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
        val androidId = Utils.getAndroidID(contentResolver)
        Log.d(TAG, "onCreate: androidId $androidId")

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        window.decorView.setOnApplyWindowInsetsListener { view, windowInsets ->
            windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
            view.onApplyWindowInsets(windowInsets)
        }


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
        val isShowing = dialogDownload?.isShowing ?: false
        Log.i(TAG, "downloadApkFile: already downloading:: ${isShowing}")
        if (!isShowing) {
            showProgressDialog()
            viewModel.downloadApk(message, apkFile)
        }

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
        mqttClient = MQTTClient(this, Constants.mqttUrl, clientID)
        val serviceRunning = foregroundServiceRunning()
        Log.d(TAG, "onCreate: foregroundServiceRunning $serviceRunning")
        val serviceIntent = Intent(this, MqttForegroundService::class.java)
        if (!serviceRunning) {
            startService(serviceIntent)
            bindService(serviceIntent, serviceConnection, BIND_IMPORTANT)
        }
        lifecycleScope.launch {
            val port = PreferencesManager.get<String>(Keys.LOCKER_PORT)
            if (port == null) {
                startLockerPortScan()
            }
//            if (GlobalManager.weightPort==null){
//                startWeightPortScan()
//            }
            Log.d(TAG, "initUI: checking SerialPort with LOCKER_PORT::${GlobalManager.port}")
            Log.d(TAG, "initUI: checking Weightport with WEIGHT_PORT::${GlobalManager.weightPort}")
        }

        KioskUtil.setDeviceOwner(this@MainActivity)
        val numberOfLocker = PreferencesManager.get<Int>(Keys.NUMBER_OF_LOCKERS)
        Log.d(TAG, "initUI: numberOfLocker $numberOfLocker")
        if (numberOfLocker == null) {
            viewModel.getBoxType()
        }

        val otp = PreferencesManager.get<OtpListResponse>(Keys.OFFLINE_OTP)
        if (otp == null) {
            viewModel.createOtp()
        }
//        resetInactivityTimer()
//        internetListener.register()
    }

    private fun startLiveExternal() {
        Log.i(TAG, "startLiveExternal: ")
        extractor.startFrameExtraction(
            GlobalManager.rtspUrl,
            object : ExoPlayerFrameExtractor.ExoFrameCallback {
                override fun onFrameReady(frame: String?) {
                    if (!callback.isLive) {
                        frame?.let {
                            GlobalManager.activeLiveUserIds.forEach {
                                publish(Topics.getLiveStream(it), frame)
                            }
                        }
                    } else {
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


    private fun startLockerPortScan() {
        lockerPortManager = SerialPortManager(
            context = this,
            baudRate = GlobalManager.baudRate,
            hexCommand = "f200ff2f",
            onValidPortFound = { port ->
                Log.d("MainActivity", "Found working port: $port")
                PreferencesManager.put(port, Keys.LOCKER_PORT)
            },
            onDataReceived = { status ->
                Log.d("MainActivity", "Received status byte: $status")
            }
        )

        lifecycleScope.launch {
            lockerPortManager.startScanningPort()
        }
    }

    private fun startWeightPortScan() {
        Log.d(TAG, "startWeightPortScan: ")
        weightPortManager = WeightPortManager(
            context = this,
            baudRate = GlobalManager.baudRateWeight,
            hexCommand = "ff",
            onValidPortFound = { port ->
                Log.d("MainActivity", "Found weight Sensor working port: $port")
                PreferencesManager.put(port, Keys.WEIGHT_PORT)
//                PreferencesManager.put(port, Keys.LOCKER_PORT)

            },
            onDataReceived = { status ->
                Log.d("MainActivity", "Received status byte string: $status")
            }
        )
        lifecycleScope.launch {
            delay(5000)
            weightPortManager.startScanningPort()
        }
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

    fun openBoxFragment(door: String?, pin: String? = null) {
        if (BoxControlFragment.isRunning) {
            BoxControlFragment.updateDoor(door)
        } else {
//            inactivityHandler.stop()
            val boxControlFragment = BoxControlFragment().apply {
                arguments = Bundle().apply {
                    putString("door", door)
                    putString("pin", pin)
                }
            }
            replaceFragment(boxControlFragment, true)
        }
    }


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
                    Toast.success(this@MainActivity, "Server", "Server Connection Successful")
                } else {
                    Toast.error(this@MainActivity, "Error", error)
                }
            }
        }
    }

    override fun closeAPP() {
//        finishAffinity()
    }

    override fun sendThumbnail(liveStreamImage: String) {
        Log.d(TAG, "sendThumbnail:surfaceAvailable $surfaceAvailable")
        if (uvcCamera != null) {
            CoroutineScope(Dispatchers.IO).launch {
                if (!callback.isLive && !callback.isDelivery) {
                    callback.isThumbnailSent = false
                    val success = callback.sendThumbnailToMqtt(liveStreamImage)
                }
            }
        }
    }

    override fun startLiveStream(isExternal: Boolean) {
        Log.d(TAG, "startLiveStream:surfaceAvailable $surfaceAvailable")
        if (isExternal) {
            startLiveExternal()
            return
        }
        if (uvcCamera == null) {
            Log.d(TAG, "startLiveStream: uvcCamera == null")
            CoroutineScope(Dispatchers.Main).launch {
                android.widget.Toast.makeText(this@MainActivity, "Camera not found", android.widget.Toast.LENGTH_SHORT).show()
                initStreamCamera()
            }
            return
        }
        callback.isLive = true
        if (callback.isDelivery){
            callback.stopProcessing()
            callback.isDelivery=false
            Log.d(TAG, "startLiveStream: stopping delivery stream")
        }
        if (GlobalManager.activeLiveUserIds.isNotEmpty()) {
            callback.startProcessing()
        }
    }

    override fun stopLiveStream() {

        extractor.stopFrameExtraction()

        callback.isLive = false
        if (callback.isDelivery) return
        if (GlobalManager.activeLiveUserIds.isEmpty()) {
            Log.d(TAG, "stopLiveStream: ")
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
        inactivityHandler.resetTimer()
        if (viewModel.internetLiveData.value == true) {
            viewModel.checkTrackingNumber(
                TrackingNumberRequest(
                    barcode.replace(Regex("[,;:=]"), ""),
                    boxID
                )
            )
        } else {
            val list = Paper.book().read(Keys.TN_LIST, ArrayList())
                ?: ArrayList<TrackingNumberMessage>()
            val matchingModel = list.find { it.trackingNumber == barcode }
            if (matchingModel != null) {
                openBoxFragment(matchingModel.box_locker_string.door, matchingModel.otp)
                list.remove(matchingModel)
                Paper.book().write(Keys.TN_LIST, list)
            } else {
                showCustomSnackbar("Offline Tracking Number Is not valid", false)
            }
        }
        // Process scanned barcode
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
        Log.d(TAG, "surfaceCreated: calling")
        surfaceAvailable=true
        if(uvcCamera==null){
            initStreamCamera()
        }else{
            Log.d(TAG, "onResume: uvcCamera!=null")
            if (rtmpUSB?.isOnPreview==true)return
            rtmpUSB!!.startPreview(uvcCamera, width, height)
            callback.setActivity(this@MainActivity)
            uvcCamera?.setFrameCallback(callback, PIXEL_FORMAT_YUV420SP)
        }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        Log.d(TAG, "surfaceChanged: calling")
        surfaceAvailable=holder.surface.isValid
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        Log.d(TAG, "surfaceDestroyed: calling")
        surfaceAvailable=false

    }

    override fun onDestroy() {

        if (uvcCamera!=null){
            rtmpUSB?.stopPreview(uvcCamera)
            uvcCamera?.setFrameCallback(null,0)
            uvcCamera!!.destroy()
            uvcCamera = null
        }
        super.onDestroy()
//        internetListener.unregister()
    }

    override fun onPause() {
        super.onPause()
        Log.d(TAG, "onPause: is called")
        inactivityHandler.stop()
        rtmpUSB?.stopPreview(uvcCamera)
        uvcCamera?.setFrameCallback(null,0)
    }

    override fun onStop() {
        super.onStop()
        Log.d(TAG, "onStop: is called: isServiceBound$isServiceBound")
        if (isServiceBound) {
            try {
                foregroundService?.setDataUpdateListener(null)
                unbindService(serviceConnection)
            } catch (e: Exception) {
                e.printStackTrace()
            }
            isServiceBound = false
        }
    }
    override fun onUserInteraction() {
        super.onUserInteraction()
        if (!BoxControlFragment.isRunning){
            inactivityHandler.resetTimer()
        }
    }

    override fun onResume() {
        super.onResume()
        Log.d(TAG, "onResume: called")
        inactivityHandler.startTimer()


    }

    private var deliveryStreamJob: Job? = null
    fun handleButtonClick() {
        if (!callback.isDelivery && !callback.isLive) {
            startDeliveryStream()
            deliveryStreamJob?.cancel()
            deliveryStreamJob = lifecycleScope.launch {
                delay(10_000)
                stopDeliveryStream()
            }
        }
    }

    private fun stopDeliveryStream() {
        Log.d(TAG, "stopPreview: from job is Live:${callback.isLive}")
        callback.isDelivery = false
        if (!callback.isLive) {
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
            callback.startProcessing()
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