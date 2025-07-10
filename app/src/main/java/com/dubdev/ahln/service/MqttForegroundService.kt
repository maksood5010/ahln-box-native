package com.dubdev.ahln.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.dubdev.ahln.MainActivity
import com.dubdev.ahln.R
import com.dubdev.ahln.ndk.DoorsManagerActivity
import com.dubdev.ahln.repo.MqttRepository
import com.dubdev.ahln.utils.Constants
import com.dubdev.ahln.utils.GlobalManager
import com.dubdev.ahln.utils.Topics
import org.eclipse.paho.client.mqttv3.IMqttActionListener
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.IMqttToken
import org.eclipse.paho.client.mqttv3.MqttCallback
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.json.JSONObject
import java.io.BufferedReader
import java.io.DataOutputStream
import java.io.InputStreamReader
import java.util.Timer
import java.util.TimerTask

class MqttForegroundService : Service() {
    private var timer: Timer? = null
    private var handler: Handler? = null
    val TAG = "ForegroundService"
    val mqttClient = GlobalManager.mqttClient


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
        startCheckingTask()
        connectMQTT()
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
        dataUpdateListener?.isConnected(mqttClient?.isConnected())
//        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
//        val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
//        val now = Date()
//        val json = JSONObject().apply {
//            put("date", dateFormat.format(now))
//            put("time", timeFormat.format(now))
//            put("serverStatus", "true")
//        }
//        val mqttTopic = "ahlanBox/ahlanBox_${boxId}/timeDateTopic"
//        publish(mqttTopic, json.toString())
    }

    private fun stopTimerTask() {
        Log.d(TAG, "BackgroundService: stopTimerTask: ")
        timer?.cancel()
        timer = null
        mqttClient?.disconnect()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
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
        fun isConnected(isConnected: Boolean?)
        fun startLiveStream()
        fun stopLiveStream()
    }


    fun connectMQTT(keepAliveInterval: Int = 60) {

        val username = Constants.MQTT_USERNAME
        val pwd = Constants.MQTT_PASSWORD
        mqttClient?.connect(username, pwd, object : IMqttActionListener {
            override fun onSuccess(asyncActionToken: IMqttToken?) {
                Log.d(this.javaClass.name, "Connection success : Connected to AWS IoT")
                val mqttTopic = Topics.mainTopic
                subscribe("$mqttTopic/#")

//                adbcommand("pm grant com.dubdev.ahln android.permission.RECORD_AUDIO")
                adbcommand("pm grant com.dubdev.ahln android.permission.READ_MEDIA_AUDIO")
                adbcommand("pm grant com.dubdev.ahln android.permission.READ_MEDIA_IMAGES")
                adbcommand("pm grant com.dubdev.ahln android.permission.READ_MEDIA_VIDEO")
                adbcommand("appops set com.dubdev.ahln MANAGE_EXTERNAL_STORAGE allow")
            }

            override fun onFailure(asyncActionToken: IMqttToken?, exception: Throwable?) {
                Log.d(this.javaClass.name, "Connection failure: ${exception.toString()}")
            }
        }, object : MqttCallback {
            override fun messageArrived(topic: String?, message: MqttMessage?) {
                val msg = "MQTT CLient 2: Receive message: ${message.toString()} from topic: $topic"
                Log.d(this.javaClass.name, msg)
                val payload = message?.toString() ?: return
                MqttRepository.postMessage(Pair(topic ?: "", payload))
                when {
                    topic == Topics.ownerBoxStatus -> {
                        publish(Topics.boxStatu, "{ true }")
                    }

                    topic == Topics.ownerDoorAction -> {
                        val json = JSONObject(payload)
                        val door = json.getString("door")
                        Log.d(TAG, "messageArrived: door is $door")
                        Log.d(TAG, "messageArrived: payload is $payload")
                        openDoorsActivity(door)
                        publish(Topics.doorLocaked, payload)
                    }

                    topic?.endsWith("liveStreamStatu") == true -> {
                        val userId = topic.split("/").getOrNull(2) ?: return
                        Log.d(TAG, "userId came from mqtt topic ::$userId")
                        if (GlobalManager.isJsonObject(payload)) {
                            val json = JSONObject(payload)
                            val status = json.getBoolean("status")
                            Log.d(TAG, "JSONObject(payload)::$json")
                            if (status) {
                                if (userId !in GlobalManager.activeLiveUserIds) {
                                    Log.d(TAG, "liveStreamStatus: activeLiveUserIds.adding")
                                    GlobalManager.activeLiveUserIds.add(userId)
                                }
                                dataUpdateListener?.startLiveStream()
                            } else {
                                if (userId in GlobalManager.activeLiveUserIds) {
                                    Log.d(TAG, "liveStreamStatus: activeLiveUserIds.removing")
                                    GlobalManager.activeLiveUserIds.remove(userId)
                                }
                                dataUpdateListener?.stopLiveStream()
                            }
                        } else {
                            if (payload == "false") {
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
                                dataUpdateListener?.startLiveStream()
                            }
                        }
                    }
                }
            }

            override fun connectionLost(cause: Throwable?) {
                cause?.printStackTrace()
                Log.d(TAG, "connectionLost: mqttClient.reconnect cause ${cause?.message}")
//                mqttClient.reconnect()
            }

            override fun deliveryComplete(token: IMqttDeliveryToken?) {
                Log.d(this.javaClass.name, "Delivery complete")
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
                    dataUpdateListener?.isConnected(false)
                }
            })
        } else {
            Log.d(this.javaClass.name, "Impossible to publish, no server connected")
            dataUpdateListener?.isConnected(false)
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
                    dataUpdateListener?.isConnected(false)

                }
            })
        } else {
            Log.d(this.javaClass.name, "Impossible to subscribe, no server connected")
            dataUpdateListener?.isConnected(false)
        }
    }


    fun openDoorsActivity(door: String?) {
        Log.d(TAG, "openDoorsActivity: is calling the door is $door")
        if (DoorsManagerActivity.isRunning) {
            DoorsManagerActivity.updateDoor(door)
        } else {
            val intent = Intent(this, DoorsManagerActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            if (door != null) {
                intent.putExtra("door", door)
            }
            startActivity(intent)
        }
    }
}