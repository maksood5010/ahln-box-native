package com.dubdev.ahln.utils

import com.dubdev.ahln.BuildConfig

object Constants {
    val CHANNEL_ID: String = "ahln"

    const val BASE_URL = "http://192.168.1.152:5001/api/"
//    const val BASE_URL = "https://api.ahln.ae/api/"



    const val MQTT_URL = "tcp://192.168.1.152:1885"
//    const val MQTT_URL = "tcp://mqtt.ahln.ae:1883"
//    const val MQTT_URL = "tcp://gaztec.ddns.net:1884"


    const val MQTT_USERNAME = "ahln_dev"
    const val MQTT_PASSWORD = "123456"
//    const val MQTT_USERNAME = "aws_user"
//    const val MQTT_PASSWORD = "alfa1234"
//    const val MQTT_USERNAME = "BF_test"
//    const val MQTT_PASSWORD = "123456"


    val apiUrl: String
        get() {
            return if(BuildConfig.DEBUG) "http://192.168.1.152:5555/api/" else "https://api.ahln.ae/api/"
        }
    val mqttUrl: String
        get() {
            return if(BuildConfig.DEBUG) "tcp://192.168.1.152:1885" else "tcp://mqtt.ahln.ae:1883"
        }
    val mqttUserName: String
        get() {
            return if(BuildConfig.DEBUG) "ahln_dev" else "aws_user"
        }
    val mqttPassword: String
        get() {
            return if(BuildConfig.DEBUG) "123456" else "alfa1234"
        }

}