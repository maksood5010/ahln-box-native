package com.dubdev.ahln

import android.Manifest.permission
import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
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
import com.dubdev.ahln.utils.Constants
import com.dubdev.ahln.utils.GlobalManager.mqttClient
import com.dubdev.ahln.utils.Keys
import com.dubdev.ahln.utils.KioskUtil
import com.dubdev.ahln.utils.MQTTClient
import com.dubdev.ahln.utils.PreferencesManager
import com.dubdev.ahln.utils.Toast
import com.dubdev.ahln.viewmodels.MainViewModel
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

@AndroidEntryPoint
class MainActivity : AppCompatActivity(), MqttForegroundService.DataUpdateListener {
    private val viewModel: MainViewModel by viewModels()

    val TAG = this.javaClass.simpleName
    var foregroundService: MqttForegroundService? = null


    private val binding: ActivityMainBinding by lazy {
        ActivityMainBinding.inflate(layoutInflater)
    }
/*
    private fun requestPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            requestPermissions(
                arrayOf<String>(
                    permission.RECORD_AUDIO, permission.CAMERA, permission.WRITE_EXTERNAL_STORAGE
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

    private fun initStreamCamera() {

    }*/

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


    @SuppressLint("HardwareIds")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(binding.root)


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
        Log.d(TAG, "onMessageArrived: $topic $message")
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
        }else{
            val intent = Intent(this, DoorsManagerActivity::class.java)
            if (door != null) {
                intent.putExtra("door", door)
            }
            doorLauncher.launch(intent)
        }
    }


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
    private fun handleScannedBarcode(barcode: String,serverStatus: Boolean) {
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


}