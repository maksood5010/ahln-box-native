package com.dubdev.ahln.utils

import com.dubdev.ahln.BuildConfig

object Constants {
    val CHANNEL_ID: String = "ahln"

    val apiUrl: String
        get() {
            return if(BuildConfig.DEBUG) "http://192.168.1.107:5555/api/" else "https://api.ahln.ae/api/"
        }
    val mqttUrl: String
        get() {
            return if(BuildConfig.DEBUG) "tcp://192.168.1.107:1885" else "tcp://mqtt.ahln.ae:1883"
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