package com.dubdev.ahln.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.dubdev.ahln.BuildConfig
import com.dubdev.ahln.MainActivity
import com.dubdev.ahln.R
import com.dubdev.ahln.api.ApiJobQueue
import com.dubdev.ahln.api.ApiService
import com.dubdev.ahln.fragments.BoxControlFragment
import com.dubdev.ahln.models.OtpListResponse
import com.dubdev.ahln.models.OtpMessageModel
import com.dubdev.ahln.models.TrackingNumberMessage
import com.dubdev.ahln.repo.MqttRepository
import com.dubdev.ahln.utils.Constants
import com.dubdev.ahln.utils.GlobalManager
import com.dubdev.ahln.utils.Keys
import com.dubdev.ahln.utils.KioskUtil
import com.dubdev.ahln.utils.PreferencesManager
import com.dubdev.ahln.utils.Topics
import com.dubdev.ahln.utils.Utils
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.gson.Gson
import dagger.hilt.android.AndroidEntryPoint
import io.paperdb.Paper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.eclipse.paho.client.mqttv3.IMqttActionListener
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.IMqttToken
import org.eclipse.paho.client.mqttv3.MqttCallback
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.json.JSONObject
import java.io.BufferedReader
import java.io.DataOutputStream
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Timer
import java.util.TimerTask
import javax.inject.Inject

@AndroidEntryPoint
class MqttForegroundService : Service() {
    @Inject
    lateinit var apiService: ApiService
    private var timer: Timer? = null
    private var handler: Handler? = null
    val TAG = "ForegroundService"
    val mqttClient = GlobalManager.mqttClient
    private var isConnected = false


    private val connectivityManager by lazy {
        applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    }


    private var dataUpdateListener: DataUpdateListener? = null

    companion object {
        var instance: MqttForegroundService? = null
            private set
    }

    fun setDataUpdateListener(listener: DataUpdateListener?) {
        dataUpdateListener = listener
    }


    private val binder: IBinder = LocalBinder()

    public inner class LocalBinder : Binder() {
        fun getService(): MqttForegroundService {
            return this@MqttForegroundService;
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createNotificationChannel()
        Log.d(TAG, "onStartCommand: called")
        val input = intent?.getStringExtra("inputExtra")
        val notificationIntent = Intent(this, MainActivity::class.java)
        val pendingIntent =
            PendingIntent.getActivity(this, 0, notificationIntent, PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, Constants.CHANNEL_ID)
            .setContentTitle(Constants.CHANNEL_ID).setContentText(input)
            .setSmallIcon(R.drawable.notification).setOngoing(true).setContentIntent(pendingIntent)
            .build()
        startForeground(1, notification, FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        Log.d(TAG, "onStartCommand: startForeground")

        handler = Handler()
        timer = Timer()
        register()
        return START_STICKY
    }


    private fun startCheckingTask() {
        timer?.schedule(object : TimerTask() {
            override fun run() {
                handler?.post {
                    // Check if the application is open
                    pingMqtt()
                    if (!GlobalManager.enableRelaunch) {
                        handler?.removeCallbacks(this)
                        stopTimerTask()
                        return@post
                    }

//                    if (!isAppOpen()) {
//                        // If the application is not open, open it
//                        openApp()
//                    }
                }
            }
        }, 0, 60000) // Check every 1 minute
    }

    private fun pingMqtt() {
        if (!Utils.isInternetAvailable(applicationContext)) {
            Log.d(TAG, "pingMqtt: No Internet Available")
            return
        }
        CoroutineScope(Dispatchers.IO).launch{
            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
            val now = Date()
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            val mqttTopic = "ahlanBox/ahlanBox_${boxId}/timeDateTopic"
            try{
                val response = apiService.serverStatus()
                Log.d(TAG, "pingMqtt: called api response $response")
                val body = response.body()
                val success = body?.success ?: false

                val json = JSONObject().apply {
                    put("date", dateFormat.format(now))
                    put("time", timeFormat.format(now))
                    put("serverStatus", success)
                }
                publish(mqttTopic, json.toString())
            }catch (e:Exception){
                Log.e(TAG, "pingMqtt: Error In api Server status", e)
                val json = JSONObject().apply {
                    put("date", dateFormat.format(now))
                    put("time", timeFormat.format(now))
                    put("serverStatus", false)
                }
                publish(mqttTopic, json.toString())

            }
        }

    }

    fun stopTimerTask() {
        Log.d(TAG, "BackgroundService: stopTimerTask: ")
        timer?.cancel()
        timer = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        dataUpdateListener?.closeAPP()
    }

//    private fun isAppOpen(): Boolean {
//        Log.d("BackgroundService", "Activity Status::${MyApplication.activityStatus}")
//
//        if (MyApplication.activityStatus == "onStop" || MyApplication.activityStatus == "onPause" || MyApplication.activityStatus == "onDestroy" || MyApplication.activityStatus == "initial") {
//            return false
//        } else {
//            return true
//        }
//    }

//    private fun openApp() {
//        adbcommand("am start -n com.dubdev.ahln/com.dubdev.ahln.MainActivity")
//        Log.d("BackgroundService", "Opening the app")
//        Log.d("BackgroundService", "Opening the app")
////		val intent: Intent = packageManager?.getLaunchIntentForPackage("com.dubdev.ahln") ?: return
////		Log.d("BackgroundService", "Opening the app::2")
////		intent.putExtra("data", "data-is-coming") // Add the URL extra to the intent
////		intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
////		Log.d("BackgroundService", "Opening the app::3")
////		startActivity(intent)
//    }


    override fun onBind(intent: Intent?): IBinder? {
        Log.d(TAG, "onBind: called returns binder")
        return binder

    }

    private fun createNotificationChannel() {
        Log.d(TAG, "createNotificationChannel: ${Constants.CHANNEL_ID}")
        val serviceChannel = NotificationChannel(
            Constants.CHANNEL_ID, Constants.CHANNEL_ID, NotificationManager.IMPORTANCE_DEFAULT
        )
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(serviceChannel)
    }

    /** CREATED BY MAKSOOD */
    fun adbcommand(command: String): String? {
        Log.d(TAG, "adbcommand: $command")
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


    interface DataUpdateListener {
        fun startLiveStream(isExternal:Boolean)
        fun stopLiveStream()
        fun openBoxControl(door: String?)
        fun mqttConnected(e: String?)
        fun sendThumbnail(liveStreamImage: String)
        fun closeAPP()
    }

    fun connectMQTT(keepAliveInterval: Int = 60) {
        isConnected = true
        val username = Constants.mqttUserName
        val pwd = Constants.mqttPassword
        mqttClient?.connect(username, pwd, object : IMqttActionListener {
            override fun onSuccess(asyncActionToken: IMqttToken?) {
                Log.d(this.javaClass.name, "Connection success : To Mqtt")
                val mqttTopic = Topics.mainTopic
                subscribe("$mqttTopic/#")
                dataUpdateListener?.mqttConnected(null)
                subscribe(Topics.updateSubscriber)
                val message="OTA Installation Success: current version:${BuildConfig.VERSION_NAME}"
                publish(Topics.updateSuccess,message)
                startCheckingTask()
            }

            override fun onFailure(asyncActionToken: IMqttToken?, exception: Throwable?) {
                Log.d(this.javaClass.name, "Connection failure: ${exception.toString()}")
                dataUpdateListener?.mqttConnected("Connection failed: ${exception.toString()}")
                val instance = FirebaseCrashlytics.getInstance()
                exception?.let { instance.recordException(it) }
                val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
                instance.log("connection lost in the Box ID:::$boxId")

            }
        }, object : MqttCallback {
            override fun messageArrived(topic: String?, message: MqttMessage?) {
                val msg = "MQTT CLient 2: Receive message: ${message.toString()} from topic: $topic"
                Log.d(this.javaClass.name, msg)
                val payload = message?.toString() ?: return
                if (dataUpdateListener==null){
                    Log.e(TAG, "messageArrived: dataUpdateListener is null need to restartApp")
                    restartAppAsDeviceOwner()
                }
                CoroutineScope(Dispatchers.Default).launch() {
                    MqttRepository.postMessage(Pair(topic ?: "", payload))
                    when {
                        topic == Topics.ownerBoxStatus -> {
                            publish(Topics.boxStatu, "{ true }")
                            Log.i(TAG, "replied in ${Topics.boxStatu} message: { true }")
                        }

                        topic == Topics.ownerDoorAction -> {
                            val json = JSONObject(payload)
                            val door = json.getString("door")
                            Log.d(TAG, "messageArrived: door is $door")
                            Log.d(TAG, "messageArrived: payload is $payload")
                            withContext(Dispatchers.Main) {
                                openBoxFragment(door)
                            }
                            publish(Topics.doorLocaked, payload)
                        }

                        topic == Topics.offlineOtp -> {
                            if (payload == "true") {
                                val otpModel: OtpListResponse =
                                    PreferencesManager.get<OtpListResponse>(
                                        Keys.OFFLINE_OTP
                                    ) ?: return@launch
                                val data = mapOf(
                                    "box_id" to otpModel.box_id,
                                    "locker1" to otpModel.locker1_list.split(","),
                                    "locker2" to otpModel.locker2_list.split(","),
                                    "locker3" to otpModel.locker3_list.split(",")
                                )

                                val json = Gson().toJson(data)
                                Log.d(TAG, "onPublish:json::$json ")
                                publish(Topics.offlineOtpBox, json)
                            }
                        }

                        topic?.endsWith("liveStreamStatu") == true -> {
                            val userId = topic.split("/").getOrNull(2) ?: return@launch
                            Log.d(TAG, "userId came from mqtt topic ::$userId")
                            if (GlobalManager.isJsonObject(payload)) {
                                val json = JSONObject(payload)
                                val status = json.getBoolean("status")
                                val isExternal = json.optString("type")=="External"
                                Log.d(TAG, "JSONObject(payload)::$json")
                                if (status) {
                                    if (userId !in GlobalManager.activeLiveUserIds) {
                                        Log.d(TAG, "liveStreamStatus: activeLiveUserIds.adding")
                                        GlobalManager.activeLiveUserIds.add(userId)
                                    }
                                    dataUpdateListener?.startLiveStream(isExternal)
                                } else {
                                    if (GlobalManager.activeLiveUserIds.isEmpty()) return@launch
                                    if (userId in GlobalManager.activeLiveUserIds) {
                                        Log.d(TAG, "liveStreamStatus: activeLiveUserIds.removing")
                                        GlobalManager.activeLiveUserIds.remove(userId)
                                    }
                                    dataUpdateListener?.stopLiveStream()
                                }
                            } else {
                                if (payload == "false") {
                                    if (GlobalManager.activeLiveUserIds.isEmpty()) return@launch
                                    if (userId in GlobalManager.activeLiveUserIds) {
                                        Log.d(TAG, "liveStreamStatus: activeLiveUserIds.removing")
                                        GlobalManager.activeLiveUserIds.remove(userId)
                                    }
                                    dataUpdateListener?.stopLiveStream()
                                } else {
                                    if (userId !in GlobalManager.activeLiveUserIds) {
                                        Log.d(TAG, "liveStreamStatus: activeLiveUserIds.adding")
                                        GlobalManager.activeLiveUserIds.add(userId)
                                    }
                                    dataUpdateListener?.startLiveStream(false)
                                }
                            }
                        }
                        topic==Topics.ownerDoorStat->{
                            publish(Topics.doorAction,GlobalManager.allDoorState.value)
                        }

                        topic == Topics.boxControl -> {
                            if (payload.isNotEmpty()){
                                adbcommand(payload)
                            }else{
                                KioskUtil.removeDeviceOwner(applicationContext)
                            }
                        }
                        topic == Topics.getAdminPassword -> {
                            if (payload.isNotEmpty()) {
                                PreferencesManager.put(payload.replace("\"", ""), Keys.ADMIN_PASS)
                            }
                        }
                        topic == Topics.updateStatus -> {
                            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
                            val androidId = Utils.getAndroidID(applicationContext.contentResolver)
                            val json = JSONObject().apply {
                                put("androidId", androidId)
                                put("box_id", boxId)
                                put("version", BuildConfig.VERSION_NAME)
                                put("Server-url", Constants.apiUrl)
                            }.toString()
                            publish(Topics.boxInfo,json)
                        }
                        topic == Topics.updateWelcomeMessage -> {
                            val messageEscaped = payload.replace("\\\"", "\"").removeSurrounding("\"")
                            PreferencesManager.put(messageEscaped, Keys.WELCOME_MSG)
                            MqttRepository.postText(messageEscaped)
                        }
                        topic == Topics.createOTP -> {
                            if (payload.isNotEmpty()&&GlobalManager.isJsonObject(payload)) {
                                val model: OtpMessageModel = Gson().fromJson(payload, OtpMessageModel::class.java)
                                Log.d(TAG, "messageArrived: model:$model")
                                withContext(Dispatchers.IO){
                                    val list:ArrayList<OtpMessageModel> = Paper.book().read(Keys.OTP_LIST, ArrayList<OtpMessageModel>()) ?: return@withContext
                                    val exists = list.any { it.OTP == model.OTP }
                                    if (!exists) {
                                        list.add(model)
                                        Paper.book().write(Keys.OTP_LIST, list)
                                    }
                                }
                            }
                        }
                        topic == Topics.createTN -> {
                            if (payload.isNotEmpty()&&GlobalManager.isJsonObject(payload)) {
                                val model: TrackingNumberMessage = Gson().fromJson(payload, TrackingNumberMessage::class.java)
                                Log.d(TAG, "messageArrived: TrackingNumberMessage:$model")
                                withContext(Dispatchers.IO){
                                    val list:ArrayList<TrackingNumberMessage> = Paper.book().read(Keys.TN_LIST, ArrayList<TrackingNumberMessage>()) ?: return@withContext
                                    val exists = list.any { it.trackingNumber == model.trackingNumber }
                                    if (!exists) {
                                        list.add(model)
                                        Paper.book().write(Keys.TN_LIST, list)
                                    }
                                }
                            }
                        }
                        topic?.endsWith("liveStreamImage") == true -> {
                            val userId = topic.split("/").getOrNull(2) ?: return@launch
                            Log.d(TAG, "messageArrived: sending liveStreamImage")
                            dataUpdateListener?.sendThumbnail(Topics.getLiveStreamImage(userId))
                        }
                        topic == Topics.getMSG->{
                            val welcomeMessage = PreferencesManager.get<String>(Keys.WELCOME_MSG) ?: ""
                            publish(Topics.sendMSG,welcomeMessage)
                        }
                    }
                }
            }

            override fun connectionLost(cause: Throwable?) {
                cause?.printStackTrace()
                Log.d(TAG, "connectionLost: mqttClient.reconnect cause ${cause?.message}")
//                mqttClient.reconnect()
                val instance = FirebaseCrashlytics.getInstance()
                cause?.let { instance.recordException(it) }
                val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
                instance.log("connection lost in the Box ID:::$boxId")

            }

            override fun deliveryComplete(token: IMqttDeliveryToken?) {
            }
        }, keepAliveInterval)
    }

    fun publish(topic: String, message: String) {
        if (mqttClient?.isConnected() == true) {
            mqttClient.publish(topic, message, 2, false, object : IMqttActionListener {
                override fun onSuccess(asyncActionToken: IMqttToken?) {
                    val msg = "Publish topic: $topic"
                    Log.d(this.javaClass.name, msg)
                }

                override fun onFailure(
                    asyncActionToken: IMqttToken?, exception: Throwable?,
                ) {
                    Log.d(this.javaClass.name, "Failed to publish message to topic")
                    dataUpdateListener?.mqttConnected("Box Is Offline, No Internet Available")
                }
            })
        } else {
            Log.d(this.javaClass.name, "Impossible to publish, no server connected")
            dataUpdateListener?.mqttConnected("Box Is Offline, No Internet Available")
        }
    }
    fun reconnect(){
        if(mqttClient?.isConnected()==false){
            mqttClient.reconnect()
        }
    }

    fun subscribe(topic: String) {
        if (mqttClient?.isConnected() == true) {
            mqttClient?.subscribe(topic, 1, object : IMqttActionListener {
                override fun onSuccess(asyncActionToken: IMqttToken?) {
                    val msg = "Subscribed to: $topic"
                    Log.d(this.javaClass.name, msg)
                }

                override fun onFailure(
                    asyncActionToken: IMqttToken?,
                    exception: Throwable?,
                ) {
                    Log.d(this.javaClass.name, "Failed to subscribe: $topic")
                    dataUpdateListener?.mqttConnected("Box Is Offline, No Internet Available")

                }
            })
        } else {
            Log.d(this.javaClass.name, "Impossible to subscribe, no server connected")
            dataUpdateListener?.mqttConnected("Box Is Offline, No Internet Available")
        }
    }


    fun openBoxFragment(door: String?) {
        if (BoxControlFragment.isRunning) {
            BoxControlFragment.updateDoor(door)
        } else {
            dataUpdateListener?.openBoxControl(door)
        }
    }
    fun createJobWithQueue(topic: String,message: String) {
        ApiJobQueue.addJob {
            Log.i(TAG, "createJobWithQueue: Calling The API Now")
            publish(topic,message)
        }
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onLost(network: Network) {
            android.widget.Toast.makeText(applicationContext, "Internet connection lost", android.widget.Toast.LENGTH_SHORT).show()
            ApiJobQueue.setNetworkAvailable(false)
            val boxId = PreferencesManager.get<String>(Keys.BOX_ID) ?: ""
            FirebaseCrashlytics.getInstance().log("Internet connection lost on boxId : $boxId")
            Log.d(TAG, "onLost: Internet connection lost")
            MqttRepository.postData(false)
        }

        override fun onAvailable(network: Network) {
            MqttRepository.postData(true)
            android.widget.Toast.makeText(applicationContext, "Internet connection available", android.widget.Toast.LENGTH_SHORT).show()
            Log.d("networkCallback", "onNetworkAvailable: Mqtt is connected to wifi :: $isConnected")
            if (!isConnected){
                connectMQTT()
            }
            if (mqttClient?.isConnected()==true) {
                ApiJobQueue.setNetworkAvailable(true)
            } else {
                CoroutineScope(Dispatchers.IO).launch {
                    while (mqttClient?.isConnected() ==false) {
                        Log.w("NetworkCallback", "Waiting for MQTT to connect...")
                        delay(1000)
                        connectMQTT()
                    }
                    Log.d("NetworkCallback", "MQTT connected — processing job queue")
                    ApiJobQueue.setNetworkAvailable(true)
                }
            }
//            else if(mqttClient?.isConnected()==false){
//            }
        }
    }

    fun restartAppAsDeviceOwner() {
        Log.d(TAG, "restartAppAsDeviceOwner: ")
        // Stop foreground service
        stopForeground(true)
        stopSelf()

        // Relaunch your app activity directly
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        launchIntent?.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
        )

        // DeviceOwner apps can use startActivity safely from service
        startActivity(launchIntent)

        // Kill current process to ensure clean restart
        android.os.Process.killProcess(android.os.Process.myPid())
    }


    fun register() {
        Log.i(TAG, "register: Network Listener")
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        connectivityManager.registerNetworkCallback(request, networkCallback)
    }

    fun unregister() {
        Log.i(TAG, "unregister: Network Listener")
        connectivityManager.unregisterNetworkCallback(networkCallback)
    }

    override fun onDestroy() {
        unregister()
        super.onDestroy()
    }
}